using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Text;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Attend le retour du navigateur après la connexion Microsoft : une toute petite page web, sur ce PC seulement
/// (adresses de bouclage, donc sans question du pare-feu), qui vit le temps d'une connexion.
/// </summary>
public sealed class BrowserReturn : IDisposable
{
    private readonly List<TcpListener> _listeners = new();

    public int Port { get; }

    public BrowserReturn()
    {
        var v4 = new TcpListener(IPAddress.Loopback, 0);
        v4.Start();
        Port = ((IPEndPoint)v4.LocalEndpoint).Port;
        _listeners.Add(v4);
        try
        {
            // « localhost » mène souvent d'abord à l'adresse IPv6 : on écoute aussi là, si ce PC en a une.
            var v6 = new TcpListener(IPAddress.IPv6Loopback, Port);
            v6.Start();
            _listeners.Add(v6);
        }
        catch (SocketException)
        {
        }
    }

    /// <summary>Le code de connexion rapporté par le navigateur ; seule la réponse portant le bon numéro est acceptée.</summary>
    public async Task<string> WaitAsync(string state, CancellationToken ct)
    {
        using var stop = CancellationTokenSource.CreateLinkedTokenSource(ct);
        var found = new TaskCompletionSource<string>(TaskCreationOptions.RunContinuationsAsynchronously);
        using var cancelled = ct.Register(() => found.TrySetCanceled(ct));
        foreach (var listener in _listeners)
        {
            _ = AcceptAsync(listener, state, found, stop.Token);
        }
        try
        {
            return await found.Task;
        }
        finally
        {
            stop.Cancel();
        }
    }

    private static async Task AcceptAsync(TcpListener listener, string state, TaskCompletionSource<string> found, CancellationToken ct)
    {
        try
        {
            while (true)
            {
                var client = await listener.AcceptTcpClientAsync(ct);
                // Chacun à part : un navigateur ouvre parfois une connexion d'avance, sans rien demander.
                _ = AnswerAsync(client, state, found, ct);
            }
        }
        catch (Exception e) when (e is OperationCanceledException or SocketException or ObjectDisposedException)
        {
        }
    }

    private static async Task AnswerAsync(TcpClient client, string state, TaskCompletionSource<string> found, CancellationToken ct)
    {
        using (client)
        {
            try
            {
                var stream = client.GetStream();
                using var reader = new StreamReader(stream, Encoding.ASCII, false, 4096, leaveOpen: true);
                string line = await reader.ReadLineAsync(ct) ?? "";
                string[] parts = line.Split(' ');
                var query = parts.Length > 1 && parts[0] == "GET" ? Query(parts[1]) : new();
                while (!string.IsNullOrEmpty(await reader.ReadLineAsync(ct)))
                {
                    // le reste de la demande ne nous dit rien
                }
                bool ours = query.GetValueOrDefault("state") == state;
                string? code = ours ? query.GetValueOrDefault("code") : null;
                string text = code != null ? "C'est fait ! Vous pouvez fermer cet onglet et revenir au launcher."
                    : ours ? "La connexion a été annulée. Revenez au launcher pour recommencer." : "Rien à voir ici.";
                byte[] body = Encoding.UTF8.GetBytes("<!doctype html><html lang=fr><meta charset=utf-8><title>Valcombe</title>"
                    + "<body style=\"background:#0f0a0e;color:#f1e6cc;font:20px Georgia,serif;text-align:center;padding-top:18vh\">"
                    + $"<p style=\"color:#e2bd63;font-size:30px\">Les Cendres de Valcombe</p><p>{text}</p>");
                byte[] head = Encoding.ASCII.GetBytes($"HTTP/1.1 {(ours ? "200 OK" : "404 Not Found")}\r\nContent-Type: text/html; charset=utf-8\r\n"
                    + $"Content-Length: {body.Length}\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n");
                await stream.WriteAsync(head, CancellationToken.None);
                await stream.WriteAsync(body, CancellationToken.None);
                await stream.FlushAsync(CancellationToken.None);
                if (code != null)
                {
                    found.TrySetResult(code);
                }
                else if (ours)
                {
                    found.TrySetException(new InvalidOperationException("La connexion a été annulée sur la page de Microsoft."));
                }
            }
            catch (Exception e) when (e is IOException or OperationCanceledException or SocketException or ObjectDisposedException)
            {
            }
        }
    }

    /// <summary>Les valeurs de l'adresse demandée (« /?code=...&amp;state=... »).</summary>
    private static Dictionary<string, string> Query(string target)
    {
        var values = new Dictionary<string, string>();
        int mark = target.IndexOf('?');
        foreach (string pair in mark < 0 ? Array.Empty<string>() : target[(mark + 1)..].Split('&'))
        {
            int eq = pair.IndexOf('=');
            if (eq > 0)
            {
                values[pair[..eq]] = Uri.UnescapeDataString(pair[(eq + 1)..].Replace('+', ' '));
            }
        }
        return values;
    }

    public void Dispose()
    {
        foreach (var l in _listeners)
        {
            l.Stop();
        }
    }
}
