using System.IO;
using System.Text.RegularExpressions;
using Microsoft.Win32;

namespace Valcombe.Launcher.Services;

/// <summary>Une invitation à jouer : le nom du serveur (ou de son hôte) et son adresse.</summary>
/// <remarks>
/// Elle voyage dans un lien, <c>valcombe://rejoindre/adresse/nom</c>, que Windows ouvre avec ce launcher. Les messageries
/// ne rendent pas toutes ce lien cliquable : le message entier se colle aussi dans « Choisir le serveur ». Un lien peut
/// venir de n'importe qui : l'adresse est vérifiée ici, et rien ne se fait sans l'accord du joueur.
/// </remarks>
public sealed record Invitation(string Name, string Address)
{
    private const string Scheme = "valcombe";
    private const int MaxName = 40;

    private static readonly Regex LinkForm = new(@"valcombe://rejoindre/([^/\s?#]+)(?:/([^\s?#/]*))?", RegexOptions.IgnoreCase | RegexOptions.CultureInvariant);
    private static readonly Regex AddressForm = new(@"^(?=.{1,260}$)[A-Za-z0-9](?:[A-Za-z0-9.\-]*[A-Za-z0-9])?(?::(\d{1,5}))?$", RegexOptions.CultureInvariant);

    private static readonly Regex AroundAddress = new(@"^[a-z]+://|/+$", RegexOptions.IgnoreCase | RegexOptions.CultureInvariant);
    private static readonly Regex Spaces = new(@"\s*:\s*", RegexOptions.CultureInvariant);

    public string Link => $"{Scheme}://rejoindre/{Address}/{Uri.EscapeDataString(Name)}";

    /// <summary>Le message à envoyer à ses amis : une phrase, la marche à suivre et le lien.</summary>
    public string Message => $"{Name} t'invite à une soirée Valcombe ! Copie ce message et ouvre le launcher : il te propose de nous rejoindre. {Link}";

    /// <summary>L'invitation contenue dans ce texte (message entier, lien seul, ou simple adresse), ou null.</summary>
    public static Invitation? Parse(string? text)
    {
        text = (text ?? "").Trim();
        if (text.Length is 0 or > 2000)
        {
            return null;
        }
        var m = LinkForm.Match(text);
        if (m.Success)
        {
            string address = m.Groups[1].Value;
            return IsAddress(address) ? new Invitation(CleanName(Uri.UnescapeDataString(m.Groups[2].Value), address), address) : null;
        }
        // Une adresse toute seule, comme on se les donnait avant : elle porte un point ou un port, sinon c'est un mot.
        // Les sites d'hébergeurs la donnent parfois avec des espaces ou un « https:// » : on les retire.
        text = Spaces.Replace(AroundAddress.Replace(text, ""), ":");
        bool looksRight = text.Contains('.') || text.Contains(':') || text.Equals("localhost", StringComparison.OrdinalIgnoreCase);
        return IsAddress(text) && looksRight ? new Invitation(text, text) : null;
    }

    /// <summary>La même adresse sous le nom choisi par le joueur ; vide, elle garde le sien.</summary>
    public Invitation Named(string name) => string.IsNullOrWhiteSpace(name) ? this : this with { Name = CleanName(name, Address) };

    private static bool IsAddress(string s)
    {
        var m = AddressForm.Match(s);
        return m.Success && (!m.Groups[1].Success || int.Parse(m.Groups[1].Value) is > 0 and < 65536);
    }

    private static string CleanName(string name, string address)
    {
        name = new string(name.Where(c => !char.IsControl(c)).ToArray()).Trim();
        return name.Length == 0 ? address : name.Length > MaxName ? name[..MaxName] : name;
    }

    /// <summary>Le message par lequel un launcher ouvert par un lien passe l'invitation à celui qui tourne déjà.</summary>
    private static string HandOff => Path.Combine(Paths.DataDir, "invitation.txt");

    public static void Leave(string link)
    {
        Directory.CreateDirectory(Paths.DataDir);
        File.WriteAllText(HandOff, link);
    }

    /// <summary>L'invitation laissée par un autre launcher, retirée aussitôt lue ; null s'il n'y en a pas.</summary>
    public static Invitation? Take()
    {
        try
        {
            if (!File.Exists(HandOff))
            {
                return null;
            }
            string text = File.ReadAllText(HandOff);
            File.Delete(HandOff);
            return Parse(text);
        }
        catch (Exception ex) when (ex is IOException or UnauthorizedAccessException)
        {
            return null; // en cours d'écriture : au prochain passage
        }
    }

    /// <summary>Confie les liens valcombe:// à ce launcher, pour ce compte Windows seulement.</summary>
    public static void Register()
    {
        try
        {
            string? exe = Environment.ProcessPath;
            if (exe == null)
            {
                return;
            }
            using var root = Registry.CurrentUser.CreateSubKey(@"Software\Classes\" + Scheme);
            root.SetValue("", "URL:Invitation Valcombe");
            root.SetValue("URL Protocol", "");
            using var command = root.CreateSubKey(@"shell\open\command");
            command.SetValue("", $"\"{exe}\" --inviter \"%1\"");
        }
        catch (Exception ex)
        {
            CrashReport.Log("Liens d'invitation non enregistrés : " + ex.Message); // le message collé marche quand même
        }
    }
}
