using System.Diagnostics;
using System.IO;
using System.Reflection;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Mise à jour automatique du launcher : si la dernière version publiée annonce un launcher
/// plus récent, on le télécharge (empreinte vérifiée), on prend sa place et on redémarre.
/// Windows autorise à renommer un exe en cours d'exécution : l'ancien devient « .old.exe »
/// et il est supprimé au démarrage suivant. Si l'échange échoue en route, l'ancien exe est remis
/// en place : le launcher n'est jamais laissé sans exe. Une version déjà essayée qui ne s'est pas
/// installée (l'exe publié porte un numéro plus ancien que l'annonce) n'est pas retentée en boucle.
/// </summary>
public static class Updater
{
    public static Version Current => Assembly.GetExecutingAssembly().GetName().Version ?? new Version(0, 0);

    private static string ExePath => Environment.ProcessPath
        ?? Path.Combine(AppContext.BaseDirectory, "ValcombeLauncher.exe");

    private static string OldPath => Path.ChangeExtension(ExePath, ".old.exe");

    private static string NextPath => Path.ChangeExtension(ExePath, ".update.exe");

    /// <summary>Note de la dernière version essayée : un essai qui n'a pas pris n'est pas refait.</summary>
    private static string TriedPath => Path.ChangeExtension(ExePath, ".update-essayee.txt");

    /// <summary>Supprime l'ancien exe laissé par une mise à jour précédente.</summary>
    public static void CleanUp()
    {
        for (int i = 0; i < 10 && File.Exists(OldPath); i++)
        {
            try
            {
                File.Delete(OldPath);
            }
            catch (IOException)
            {
                Thread.Sleep(300); // l'ancien processus finit de se fermer
            }
            catch (UnauthorizedAccessException)
            {
                Thread.Sleep(300);
            }
        }
        TryDelete(NextPath);
        // La version essayée est bien là : la note ne sert plus.
        if (Tried() is { } tried && Version.TryParse(tried, out var v) && v <= Current)
        {
            TryDelete(TriedPath);
        }
    }

    /// <summary>Le launcher annoncé est-il plus récent que celui-ci ?</summary>
    public static bool IsNewer(LauncherInfo? info) =>
        info != null && Version.TryParse(info.Version, out var v) && v > Current;

    /// <summary>
    /// Cette version a déjà été installée une fois et le launcher qui a redémarré est toujours plus ancien :
    /// l'exe publié ne correspond pas à l'annonce, le retélécharger n'y changerait rien.
    /// </summary>
    public static bool AlreadyTried(LauncherInfo? info) =>
        info != null && IsNewer(info) && Tried() == info.Version;

    /// <summary>
    /// Télécharge et installe la nouvelle version, puis la relance. Renvoie false si rien n'a été fait.
    /// Lève une <see cref="UpdateException"/> si l'échange a échoué (l'ancien launcher est alors resté en place).
    /// </summary>
    public static async Task<bool> UpdateAsync(Release release, IProgress<(string, double)> progress, CancellationToken ct = default)
    {
        var info = release.Manifest.Launcher;
        if (!IsNewer(info) || AlreadyTried(info) || !release.Assets.TryGetValue(info!.FileName, out var url))
        {
            return false;
        }
        CleanUp(); // avant le téléchargement : CleanUp jette un « .update.exe » resté d'un essai précédent
        string next = NextPath;
        try
        {
            await Http.DownloadTrustedAsync(url, next, info.Sha512,
                new Progress<double>(p => progress.Report(($"Mise à jour du launcher vers la version {info.Version}…", p))), ct);
        }
        catch (Exception ex) when (ex is not OperationCanceledException)
        {
            TryDelete(next);
            throw new UpdateException($"téléchargement de la version {info.Version} impossible ({ex.Message})", ex);
        }
        bool moved = false;
        try
        {
            File.Move(ExePath, OldPath, overwrite: true);
            moved = true;
            File.Move(next, ExePath);
            File.WriteAllText(TriedPath, info.Version);
            Process.Start(new ProcessStartInfo(ExePath) { WorkingDirectory = AppContext.BaseDirectory, UseShellExecute = false });
            return true;
        }
        catch (Exception ex)
        {
            // Retour en arrière : l'ancien exe reprend sa place, la version téléchargée est jetée.
            if (moved)
            {
                try
                {
                    if (File.Exists(ExePath))
                    {
                        File.Delete(ExePath);
                    }
                    File.Move(OldPath, ExePath);
                }
                catch (Exception)
                {
                    // L'ancien exe reste sous le nom « .old.exe » : le message le dit.
                    throw new UpdateException($"installation de la version {info.Version} interrompue ({ex.Message}). "
                        + $"Renommez « {Path.GetFileName(OldPath)} » en « {Path.GetFileName(ExePath)} » pour retrouver le launcher", ex);
                }
            }
            TryDelete(next);
            TryDelete(TriedPath);
            throw new UpdateException($"installation de la version {info.Version} impossible ({ex.Message})", ex);
        }
    }

    private static string? Tried()
    {
        try
        {
            return File.Exists(TriedPath) ? File.ReadAllText(TriedPath).Trim() : null;
        }
        catch (Exception)
        {
            return null;
        }
    }

    private static void TryDelete(string path)
    {
        try
        {
            if (File.Exists(path))
            {
                File.Delete(path);
            }
        }
        catch (Exception)
        {
            // au prochain démarrage
        }
    }
}

/// <summary>La mise à jour du launcher a échoué ; le launcher en cours reste utilisable.</summary>
public sealed class UpdateException(string message, Exception inner) : Exception(message, inner);
