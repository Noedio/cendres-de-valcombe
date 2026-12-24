using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Sockets;
using System.Text;
using System.Text.RegularExpressions;
using System.Xml.Linq;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Ouvre les ports de la soirée sur la box, à la place de l'hôte (UPnP, « Internet Gateway Device ») : la box est cherchée
/// sur le réseau local, puis on lui demande de renvoyer chaque port vers ce PC. Les ouvertures portent le nom de Valcombe,
/// expirent d'elles-mêmes après douze heures quand la box le permet, et sont retirées à la fermeture de la soirée.
/// </summary>
public sealed class Upnp
{
    private const string Label = "Valcombe";
    private const int LeaseSeconds = 12 * 3600;

    private static readonly string[] Targets =
    {
        "urn:schemas-upnp-org:device:InternetGatewayDevice:1",
        "urn:schemas-upnp-org:device:InternetGatewayDevice:2",
        "urn:schemas-upnp-org:service:WANIPConnection:1",
        "urn:schemas-upnp-org:service:WANPPPConnection:1",
    };

    /// <summary>La box a répondu par une erreur UPnP (718 : port déjà pris ; 725 : durée refusée ; 606 : interdit).</summary>
    public sealed class RefusedException(int code) : Exception($"la box a refusé (code {code})")
    {
        public int Code { get; } = code;
    }

    private readonly Uri _control;
    private readonly string _service;
    private readonly string _me;
    private readonly List<(int Port, string Protocol)> _open = new();

    private Upnp(Uri control, string service, string me)
    {
        _control = control;
        _service = service;
        _me = me;
    }

    // Une box répond en quelques millisecondes : pas les dix minutes d'un téléchargement, et jamais par un proxy.
    private static readonly HttpClient Client = new(new HttpClientHandler { UseProxy = false, AllowAutoRedirect = false })
    {
        Timeout = TimeSpan.FromSeconds(6), MaxResponseContentBufferSize = 1 << 20,
    };

    /// <summary>La box du réseau, ou null si aucune ne répond (UPnP coupé, ou réseau sans box).</summary>
    public static async Task<Upnp?> FindAsync(CancellationToken ct = default)
    {
        var tried = new HashSet<string>();
        await foreach (string location in SearchAsync(ct))
        {
            if (tried.Add(location) && Uri.TryCreate(location, UriKind.Absolute, out var uri) && await DescribeAsync(uri, ct) is { } box)
            {
                return box;
            }
        }
        return null;
    }

    /// <summary>Les adresses de description annoncées sur le réseau local, au fil des réponses, trois secondes au plus.</summary>
    private static async IAsyncEnumerable<string> SearchAsync([System.Runtime.CompilerServices.EnumeratorCancellation] CancellationToken ct)
    {
        using var udp = new UdpClient(new IPEndPoint(IPAddress.Any, 0));
        var everyone = new IPEndPoint(IPAddress.Parse("239.255.255.250"), 1900);
        foreach (string target in Targets)
        {
            byte[] ask = Encoding.ASCII.GetBytes("M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: " + target + "\r\n\r\n");
            await udp.SendAsync(ask, everyone, ct);
        }
        using var stop = CancellationTokenSource.CreateLinkedTokenSource(ct);
        stop.CancelAfter(TimeSpan.FromSeconds(3));
        while (true)
        {
            UdpReceiveResult answer;
            try
            {
                answer = await udp.ReceiveAsync(stop.Token);
            }
            catch (OperationCanceledException) when (!ct.IsCancellationRequested)
            {
                yield break;
            }
            var m = Regex.Match(Encoding.ASCII.GetString(answer.Buffer), @"^LOCATION:\s*(\S+)", RegexOptions.IgnoreCase | RegexOptions.Multiline);
            // La description doit venir de l'appareil qui répond : personne ne nous envoie parler à un autre.
            if (m.Success && Uri.TryCreate(m.Groups[1].Value, UriKind.Absolute, out var uri) && uri.Scheme == Uri.UriSchemeHttp
                && uri.Host == answer.RemoteEndPoint.Address.ToString())
            {
                yield return m.Groups[1].Value;
            }
        }
    }

    /// <summary>Lit la fiche d'un appareil : c'est une box s'il offre une connexion Internet à piloter.</summary>
    public static async Task<Upnp?> DescribeAsync(Uri location, CancellationToken ct = default)
    {
        try
        {
            var sheet = XDocument.Parse(await Client.GetStringAsync(location, ct));
            foreach (var service in sheet.Descendants().Where(e => e.Name.LocalName == "service"))
            {
                string Of(string name) => service.Elements().FirstOrDefault(e => e.Name.LocalName == name)?.Value.Trim() ?? "";
                string type = Of("serviceType");
                if (!type.Contains(":WANIPConnection:") && !type.Contains(":WANPPPConnection:"))
                {
                    continue;
                }
                string root = sheet.Descendants().FirstOrDefault(e => e.Name.LocalName == "URLBase")?.Value.Trim() ?? "";
                var control = new Uri(root.Length > 0 ? new Uri(root) : location, Of("controlURL"));
                if (control.Host != location.Host)
                {
                    continue;
                }
                using var probe = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
                probe.Connect(location.Host, 1900); // rien n'est envoyé : Windows dit par quelle adresse ce PC joint la box
                return new Upnp(control, type, ((IPEndPoint)probe.LocalEndPoint!).Address.ToString());
            }
        }
        catch (Exception ex) when (ex is HttpRequestException or TaskCanceledException or System.Xml.XmlException or UriFormatException or SocketException)
        {
            ct.ThrowIfCancellationRequested();
        }
        return null;
    }

    /// <summary>L'adresse que la box a sur Internet, ou null si elle ne la dit pas.</summary>
    public async Task<string?> ExternalAddressAsync(CancellationToken ct = default)
    {
        var answer = await CallAsync("GetExternalIPAddress", ct);
        string ip = answer.Descendants().FirstOrDefault(e => e.Name.LocalName == "NewExternalIPAddress")?.Value.Trim() ?? "";
        return IPAddress.TryParse(ip, out _) ? ip : null;
    }

    /// <summary>Renvoie ce port de la box vers le même port de ce PC. Lève <see cref="RefusedException"/> si elle refuse.</summary>
    public async Task OpenAsync(int port, string protocol, CancellationToken ct = default)
    {
        async Task Ask(int lease) => await CallAsync("AddPortMapping", ct, ("NewRemoteHost", ""), ("NewExternalPort", port.ToString()),
            ("NewProtocol", protocol), ("NewInternalPort", port.ToString()), ("NewInternalClient", _me), ("NewEnabled", "1"),
            ("NewPortMappingDescription", Label), ("NewLeaseDuration", lease.ToString()));
        try
        {
            await Ask(LeaseSeconds);
        }
        catch (RefusedException e) when (e.Code is 725 or 402)
        {
            await Ask(0); // cette box ne connaît que les ouvertures sans fin : elle est refermée avec la soirée
        }
        _open.Add((port, protocol));
    }

    /// <summary>Referme ce que cette soirée a ouvert.</summary>
    public async Task CloseAsync(CancellationToken ct = default)
    {
        foreach (var (port, protocol) in _open.ToList())
        {
            try
            {
                await CallAsync("DeletePortMapping", ct, ("NewRemoteHost", ""), ("NewExternalPort", port.ToString()), ("NewProtocol", protocol));
            }
            catch (Exception ex) when (ex is RefusedException or HttpRequestException or TaskCanceledException or System.Xml.XmlException)
            {
                CrashReport.Log($"Box : port {port} ({protocol}) non refermé : {ex.Message}");
            }
            _open.Remove((port, protocol));
        }
    }

    private async Task<XDocument> CallAsync(string action, CancellationToken ct, params (string Name, string Value)[] args)
    {
        XNamespace soap = "http://schemas.xmlsoap.org/soap/envelope/";
        XNamespace service = _service;
        var body = new XElement(soap + "Envelope", new XAttribute(XNamespace.Xmlns + "s", soap),
            new XAttribute(soap + "encodingStyle", "http://schemas.xmlsoap.org/soap/encoding/"),
            new XElement(soap + "Body", new XElement(service + action, new XAttribute(XNamespace.Xmlns + "u", service),
                args.Select(a => new XElement(a.Name, a.Value)))));
        using var request = new HttpRequestMessage(HttpMethod.Post, _control)
        {
            Content = new StringContent("<?xml version=\"1.0\"?>\r\n" + body.ToString(SaveOptions.DisableFormatting), Encoding.UTF8, "text/xml"),
        };
        request.Headers.TryAddWithoutValidation("SOAPAction", $"\"{_service}#{action}\"");
        using var answer = await Client.SendAsync(request, ct);
        string text = await answer.Content.ReadAsStringAsync(ct);
        if (!answer.IsSuccessStatusCode)
        {
            var code = Regex.Match(text, @"<(?:\w+:)?errorCode>\s*(\d+)");
            throw new RefusedException(code.Success ? int.Parse(code.Groups[1].Value) : (int)answer.StatusCode);
        }
        return XDocument.Parse(text);
    }
}
