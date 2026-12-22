using System.Windows;
using Valcombe.Launcher.Services;
using Valcombe.Launcher.Services.Ssh;

namespace Valcombe.Launcher;

public partial class App : Application
{
    /// <summary>
    /// Les vérifications du serveur loué se font sans fenêtre : la fenêtre principale n'est pas créée (elle
    /// rangerait sinon le launcher dans le menu Démarrer), la vérification écrit son rapport puis le launcher se ferme.
    ///   ValcombeLauncher.exe --verifier-vps rapport.txt [--sans-telechargement]
    ///   ValcombeLauncher.exe --essai-vps rapport.txt --hote ... (voir Services/Ssh/VpsCheck.cs)
    /// </summary>
    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        WatchErrors();
        string[] args = e.Args;
        int verify = Array.IndexOf(args, "--verifier-vps");
        int trial = Array.IndexOf(args, "--essai-vps");
        string? report = verify >= 0 && verify + 1 < args.Length ? args[verify + 1]
            : trial >= 0 && trial + 1 < args.Length ? args[trial + 1] : null;
        if (report == null)
        {
            // Ouvert par un lien d'invitation alors qu'un launcher tourne déjà : il la reçoit, celui-ci se retire.
            if (args.Length > 1 && args[0] == "--inviter" && AlreadyRunning())
            {
                Invitation.Leave(args[1]);
                Navigating += (_, nav) => nav.Cancel = true;
                ShutdownMode = ShutdownMode.OnExplicitShutdown;
                Dispatcher.InvokeAsync(Shutdown);
                return;
            }
            // Premier lancement depuis Téléchargements : proposer de s'installer ; si le launcher installé s'ouvre à
            // la place, celui-ci se ferme sans montrer sa fenêtre.
            if (args.Length == 0 && Installer.OfferIfNeeded())
            {
                Navigating += (_, nav) => nav.Cancel = true;
                ShutdownMode = ShutdownMode.OnExplicitShutdown;
                Dispatcher.InvokeAsync(Shutdown);
            }
            return;
        }
        // La fenêtre de StartupUri est chargée par une « navigation » de démarrage : l'annuler suffit à ne pas la créer.
        Navigating += (_, nav) => nav.Cancel = true;
        ShutdownMode = ShutdownMode.OnExplicitShutdown;
        Dispatcher.InvokeAsync(async () =>
        {
            try
            {
                var config = LauncherConfig.Load();
                if (verify >= 0)
                {
                    await VpsCheck.VerifyAsync(report, config, download: !args.Contains("--sans-telechargement"));
                }
                else
                {
                    await VpsCheck.TrialAsync(report, args, config);
                }
            }
            catch (Exception ex)
            {
                await System.IO.File.WriteAllTextAsync(report, "ERREUR : " + ex);
            }
            finally
            {
                Shutdown();
            }
        });
    }

    /// <summary>Un autre launcher, le même exe, est-il déjà ouvert ?</summary>
    private static bool AlreadyRunning()
    {
        using var me = System.Diagnostics.Process.GetCurrentProcess();
        foreach (var p in System.Diagnostics.Process.GetProcessesByName(me.ProcessName))
        {
            using (p)
            {
                try
                {
                    if (p.Id != me.Id && string.Equals(p.MainModule?.FileName, Environment.ProcessPath, StringComparison.OrdinalIgnoreCase))
                    {
                        return true;
                    }
                }
                catch (Exception)
                {
                    // processus d'un autre compte, ou en train de se fermer
                }
            }
        }
        return false;
    }

    private bool _errorShown;

    /// <summary>
    /// Une erreur imprévue ne ferme plus le launcher sans un mot : elle est écrite dans launcher.log (joint au
    /// rapport de plantage) et, si elle vient de la fenêtre, dite une fois à l'écran avant de continuer.
    /// </summary>
    private void WatchErrors()
    {
        DispatcherUnhandledException += (_, ev) =>
        {
            CrashReport.Log("Erreur imprévue : " + ev.Exception);
            if (MainWindow == null || !MainWindow.IsLoaded)
            {
                return; // la fenêtre n'a pas pu s'ouvrir : continuer laisserait un launcher invisible
            }
            ev.Handled = true;
            if (!_errorShown)
            {
                // Une fois par lancement : une erreur qui se répète (minuteur) n'ouvre pas une boîte après l'autre.
                _errorShown = true;
                MessageBox.Show("Le launcher a rencontré une erreur imprévue : " + Errors.Plain(ev.Exception)
                    + "\n\nIl continue de fonctionner. Si cela se répète, le bouton « Rapport de plantage » "
                    + "rassemble le détail pour l'hôte.", "Valcombe", MessageBoxButton.OK, MessageBoxImage.Warning);
            }
        };
        AppDomain.CurrentDomain.UnhandledException += (_, ev) =>
            CrashReport.Log("Erreur fatale : " + ev.ExceptionObject);
        TaskScheduler.UnobservedTaskException += (_, ev) =>
        {
            CrashReport.Log("Erreur d'une tâche de fond : " + ev.Exception);
            ev.SetObserved();
        };
    }
}
