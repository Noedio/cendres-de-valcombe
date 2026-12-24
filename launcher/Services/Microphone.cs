using System.Runtime.InteropServices;
using Microsoft.Win32;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Le micro, vu de Windows : le mod règle le vocal tout seul, mais il ne peut rien si Windows refuse le micro aux jeux ou
/// si aucun n'est branché. On le dit avant d'ouvrir le jeu, plutôt que de laisser le joueur parler dans le vide.
/// </summary>
public static class Microphone
{
    public enum State { Ready, Blocked, Missing }

    private const string Consent = @"SOFTWARE\Microsoft\Windows\CurrentVersion\CapabilityAccessManager\ConsentStore\microphone";

    /// <summary>La page des Paramètres de Windows où l'on autorise le micro.</summary>
    public const string SettingsPage = "ms-settings:privacy-microphone";

    public static State Check()
    {
        try
        {
            // Trois interrupteurs : celui du PC, celui du compte, et celui des applications de bureau (dont Minecraft).
            if (Denied(Registry.LocalMachine, Consent) || Denied(Registry.CurrentUser, Consent)
                || Denied(Registry.CurrentUser, Consent + @"\NonPackaged"))
            {
                return State.Blocked;
            }
            return waveInGetNumDevs() == 0 ? State.Missing : State.Ready;
        }
        catch (Exception)
        {
            return State.Ready; // dans le doute, on ne retient pas le joueur
        }
    }

    private static bool Denied(RegistryKey root, string path)
    {
        using var key = root.OpenSubKey(path);
        return key?.GetValue("Value") is string v && v.Equals("Deny", StringComparison.OrdinalIgnoreCase);
    }

    [DllImport("winmm.dll")]
    private static extern uint waveInGetNumDevs();
}
