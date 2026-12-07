using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Windows;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Installation guidée : un joueur qui lance l'exe tout juste téléchargé (dossier Téléchargements, ou dossier
/// temporaire d'un zip ouvert) se voit proposer de l'installer pour son compte Windows, sans droits d'administrateur,
/// dans %LOCALAPPDATA%\Programs\Valcombe. Le launcher installé crée ses raccourcis (Bureau, menu Démarrer) et se met à
/// jour sur place. La question n'est posée qu'au tout premier lancement (pas encore de dossier ValcombeData à côté de
/// l'exe) : un launcher déjà en service n'est jamais déplacé, ni ses données.
/// </summary>
public static class Installer
{
    public static string InstallDir => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "Valcombe");

    public static string InstalledExe => Path.Combine(InstallDir, "ValcombeLauncher.exe");

    /// <returns>vrai si le launcher installé a été lancé à la place de celui-ci, qui doit alors se fermer</returns>
    public static bool OfferIfNeeded()
    {
        string? exe = Environment.ProcessPath;
        if (exe == null || !exe.EndsWith(".exe", StringComparison.OrdinalIgnoreCase) || Directory.Exists(Paths.DataDir))
        {
            return false;
        }
        string dir = Path.GetDirectoryName(exe) ?? "";
        bool downloads = Same(dir, DownloadsDir());
        bool temporary = IsUnder(dir, Path.GetTempPath());
        if (!downloads && !temporary || Same(exe, InstalledExe))
        {
            return false;
        }
        try
        {
            if (File.Exists(InstalledExe))
            {
                MessageBox.Show("Valcombe est déjà installé sur ce PC : c'est lui qui s'ouvre, avec vos réglages et votre compte. "
                    + "Il se met à jour tout seul : le fichier téléchargé peut être supprimé.",
                    "Les Cendres de Valcombe", MessageBoxButton.OK, MessageBoxImage.Information);
                Start(InstalledExe);
                return true;
            }
            string from = downloads ? "le dossier Téléchargements" : "un dossier temporaire (le zip n'a pas été extrait)";
            MessageBoxResult answer = MessageBox.Show("Valcombe est lancé depuis " + from + ".\n\n"
                + "L'installer sur ce PC ? Il sera rangé dans « " + InstallDir + " », avec un raccourci sur le Bureau et dans "
                + "le menu Démarrer, et se mettra à jour tout seul. Aucun droit d'administrateur n'est demandé.\n\n"
                + "Non : il reste où il est, et vous pourrez le ranger vous-même.",
                "Installer Valcombe", MessageBoxButton.YesNo, MessageBoxImage.Question);
            if (answer != MessageBoxResult.Yes)
            {
                return false;
            }
            Directory.CreateDirectory(InstallDir);
            string part = InstalledExe + ".part";
            File.Copy(exe, part, overwrite: true);
            File.Move(part, InstalledExe);
            Start(InstalledExe);
            MessageBox.Show("Valcombe est installé et s'ouvre. Le fichier téléchargé ne sert plus : vous pouvez le supprimer.",
                "Installer Valcombe", MessageBoxButton.OK, MessageBoxImage.Information);
            return true;
        }
        catch (Exception ex)
        {
            MessageBox.Show("L'installation n'a pas pu se faire : " + Errors.Plain(ex) + ".\n\nValcombe s'ouvre depuis son dossier actuel.",
                "Installer Valcombe", MessageBoxButton.OK, MessageBoxImage.Warning);
            return false;
        }
    }

    private static void Start(string exe)
    {
        Process.Start(new ProcessStartInfo(exe) { UseShellExecute = true, WorkingDirectory = Path.GetDirectoryName(exe) });
    }

    private static string Norm(string path) => Path.GetFullPath(path).TrimEnd(Path.DirectorySeparatorChar, Path.AltDirectorySeparatorChar);

    private static bool Same(string a, string? b) =>
        b != null && string.Equals(Norm(a), Norm(b), StringComparison.OrdinalIgnoreCase);

    private static bool IsUnder(string dir, string root) =>
        (Norm(dir) + Path.DirectorySeparatorChar).StartsWith(Norm(root) + Path.DirectorySeparatorChar, StringComparison.OrdinalIgnoreCase);

    /// <summary>Le dossier Téléchargements de l'utilisateur, même déplacé (dossier connu de Windows).</summary>
    private static string? DownloadsDir()
    {
        try
        {
            var id = new Guid("374DE290-123F-4565-9164-39C4925E467B");
            if (SHGetKnownFolderPath(ref id, 0, IntPtr.Zero, out IntPtr ptr) == 0)
            {
                try
                {
                    return Marshal.PtrToStringUni(ptr);
                }
                finally
                {
                    Marshal.FreeCoTaskMem(ptr);
                }
            }
        }
        catch (Exception)
        {
        }
        return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads");
    }

    [DllImport("shell32.dll")]
    private static extern int SHGetKnownFolderPath(ref Guid rfid, uint flags, IntPtr token, out IntPtr path);
}
