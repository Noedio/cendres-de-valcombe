using System.Diagnostics;
using System.Windows;
using System.Windows.Controls;
using Valcombe.Launcher.Services;

namespace Valcombe.Launcher;

/// <summary>
/// La soirée réglée à la place de l'hôte : ports libres, pare-feu de Windows, box ouverte et refermée, et les amis qui se
/// présentent à la porte, acceptés d'un clic au lieu d'un pseudo à recopier.
/// </summary>
public partial class MainWindow
{
    private Upnp? _box;
    private bool _invitingFar;
    /// <summary>Les amis refusés faute d'être sur la liste, dans l'ordre où ils se sont présentés.</summary>
    private readonly List<string> _knocking = new();

    /// <summary>Un port pris par un autre programme n'est pas l'affaire de l'hôte : le suivant fait l'affaire.</summary>
    private void PickFreePorts()
    {
        int port = LocalServer.FreePort(_config.HostPort);
        if (port != _config.HostPort)
        {
            _config.HostPort = port;
            _config.Save();
            HostPortBox.Text = port.ToString();
        }
        LocalServer.PickVoicePort(port);
    }

    /// <summary>
    /// Le jeu et le vocal autorisés dans le pare-feu, une fois par couple de ports. Windows demande l'accord de l'hôte ; s'il
    /// refuse, on ne le redemande pas à chaque soirée, seulement quand il invite à distance (<paramref name="insist"/>).
    /// </summary>
    private async Task<bool> EnsureFirewallAsync(bool insist)
    {
        string ports = $"{_config.HostPort}/{LocalServer.VoicePort}";
        if (_config.HostFirewall == ports)
        {
            return true;
        }
        if (!insist && _config.HostFirewallRefused == ports)
        {
            return false;
        }
        SetStatus("Windows va demander votre accord : dites oui, c'est pour que vos amis puissent entrer.", 0);
        string? problem = await OpenFirewallAsync(_config.HostPort, LocalServer.VoicePort);
        _config.HostFirewall = problem == null ? ports : "";
        _config.HostFirewallRefused = problem == null ? "" : ports;
        _config.Save();
        SetStatus(problem ?? "", 0);
        return problem == null;
    }

    /// <summary>
    /// Règles du pare-feu de Windows pour le serveur de ce PC : le port du jeu en TCP, celui du vocal en UDP, en entrée.
    /// Les anciennes règles de Valcombe sont remplacées (pas de doublon) ; Windows demande l'accord de l'utilisateur
    /// (contrôle de compte), rien ne se fait sans lui. Renvoie null, ou ce qui a manqué.
    /// </summary>
    private static async Task<string?> OpenFirewallAsync(int game, int voice)
    {
        string rules = "netsh advfirewall firewall delete rule name=\"Valcombe (jeu)\" & "
            + "netsh advfirewall firewall delete rule name=\"Valcombe (vocal)\" & "
            + $"netsh advfirewall firewall add rule name=\"Valcombe (jeu)\" dir=in action=allow protocol=TCP localport={game} && "
            + $"netsh advfirewall firewall add rule name=\"Valcombe (vocal)\" dir=in action=allow protocol=UDP localport={voice}";
        try
        {
            using var p = Process.Start(new ProcessStartInfo("cmd.exe", "/c " + rules)
            {
                UseShellExecute = true, Verb = "runas", WindowStyle = ProcessWindowStyle.Hidden,
            });
            if (p != null)
            {
                await p.WaitForExitAsync();
            }
            return p?.ExitCode == 0 ? null
                : "Le pare-feu n'a pas pu être modifié entièrement. Un autre pare-feu (antivirus) peut aussi bloquer ces ports.";
        }
        catch (System.ComponentModel.Win32Exception ex) when (ex.NativeErrorCode == 1223)
        {
            return "Pare-feu inchangé : l'autorisation a été refusée.";
        }
        catch (Exception ex)
        {
            return "Pare-feu inchangé : " + Errors.Plain(ex) + ".";
        }
    }

    private async void AllowFirewall(object sender, RoutedEventArgs e)
    {
        bool open = await EnsureFirewallAsync(insist: true);
        HostPublicText.Text = open
            ? $"Pare-feu de Windows : le jeu (port {_config.HostPort}, TCP) et le vocal (port {LocalServer.VoicePort}, UDP) sont autorisés. "
                + "Reste la box : ces deux ports doivent y être redirigés vers ce PC."
            : StatusText.Text;
    }

    /// <summary>« Inviter des amis à distance » : pare-feu, box, adresse publique, et l'invitation est dans le presse-papiers.</summary>
    private async void InviteFar(object sender, RoutedEventArgs e)
    {
        if (_invitingFar || _server.Current != LocalServer.State.Running)
        {
            return;
        }
        _invitingFar = true;
        HostFarButton.IsEnabled = false;
        try
        {
            HostFarText.Text = "Réglage du pare-feu…";
            bool firewall = await EnsureFirewallAsync(insist: true);
            HostFarText.Text = "Réglage de votre box…";
            string? seen = null;
            string? problem = null;
            try
            {
                if (_box != null)
                {
                    await _box.CloseAsync(); // reposé à neuf : les ports ont pu changer
                }
                _box = await Upnp.FindAsync();
                if (_box == null)
                {
                    problem = "Votre box ne se laisse pas régler toute seule (option « UPnP » coupée, ou absente).";
                }
                else
                {
                    await _box.OpenAsync(_config.HostPort, "TCP");
                    await _box.OpenAsync(LocalServer.VoicePort, "UDP");
                    seen = await _box.ExternalAddressAsync();
                }
            }
            catch (Exception ex)
            {
                CrashReport.Log("Box : " + ex);
                problem = ex is Upnp.RefusedException { Code: 718 } ? "Un autre appareil de la maison utilise déjà ces ports sur la box."
                    : "Votre box a refusé d'ouvrir les ports de la soirée.";
            }
            if (_server.Current != LocalServer.State.Running)
            {
                await CloseBoxAsync(); // la soirée s'est fermée entre-temps
                HostFarText.Text = "";
                return;
            }
            string ip = (await Http.Client.GetStringAsync("https://api.ipify.org")).Trim();
            if (problem == null && seen != null && seen != ip)
            {
                problem = "Votre fournisseur d'accès partage votre adresse Internet entre plusieurs foyers : personne ne peut entrer par là.";
            }
            if (problem != null)
            {
                await CloseBoxAsync();
                HostFarText.Text = problem + " Le plus simple alors : Tailscale ou playit.gg, juste en dessous.";
                HostFarHelp.IsExpanded = true;
                return;
            }
            CopyInvitation(_config.HostPort == 25565 ? ip : $"{ip}:{_config.HostPort}");
            HostFarText.Text = "La box est ouverte pour la soirée et l'invitation est copiée : collez-la dans votre groupe. "
                + "Tout se referme avec la soirée, et l'adresse peut changer : refaites une invitation la prochaine fois."
                + (firewall ? "" : " Attention : le pare-feu de Windows n'a pas été réglé, vos amis risquent d'être bloqués.");
        }
        catch (Exception ex)
        {
            await CloseBoxAsync();
            HostFarText.Text = "L'invitation n'a pas pu être préparée : " + Errors.Plain(ex) + ".";
        }
        finally
        {
            _invitingFar = false;
            HostFarButton.IsEnabled = true;
        }
    }

    /// <summary>« Préparer le dossier » : de quoi installer Valcombe chez un hébergeur, sur le Bureau.</summary>
    private async void PrepareAway(object sender, RoutedEventArgs e)
    {
        HostAwayButton.IsEnabled = false;
        try
        {
            HostAwayText.Text = "Préparation…";
            if (_release == null)
            {
                await RefreshReleaseAsync();
            }
            if (_release == null)
            {
                HostAwayText.Text = "Version introuvable : vérifiez votre connexion à Internet.";
                return;
            }
            // Un dossier par version : rien de ce que l'hôte aurait ajouté à un ancien n'est effacé.
            string dir = System.IO.Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), "Valcombe-serveur-" + _release.Tag);
            await LocalServer.PrepareForHosterAsync(_release, dir, new Progress<(string, double)>(p => HostAwayText.Text = p.Item1));
            HostAwayText.Text = "Le dossier est sur votre Bureau : ouvrez LISEZ-MOI.txt, tout y est expliqué.";
            Process.Start(new ProcessStartInfo("explorer.exe", $"\"{dir}\""));
        }
        catch (Exception ex)
        {
            HostAwayText.Text = "Le dossier n'a pas pu être préparé : " + Errors.Plain(ex) + ".";
        }
        finally
        {
            HostAwayButton.IsEnabled = true;
        }
    }

    private async Task CloseBoxAsync()
    {
        var box = _box;
        _box = null;
        if (box != null)
        {
            await box.CloseAsync();
        }
    }

    // ------------------------------------------------------------------
    // Les amis à la porte
    // ------------------------------------------------------------------
    /// <summary>Relève ceux que le serveur vient de refuser, et ceux que l'hôte a acceptés depuis le jeu.</summary>
    private void ReadTheDoor()
    {
        bool changed = false;
        while (_server.Knocks.TryDequeue(out string? name))
        {
            if (_knocking.Count < 8 && !_knocking.Contains(name, StringComparer.OrdinalIgnoreCase))
            {
                _knocking.Add(name);
                changed = true;
            }
        }
        while (_server.Welcomed.TryDequeue(out string? name))
        {
            changed |= _knocking.RemoveAll(n => n.Equals(name, StringComparison.OrdinalIgnoreCase)) > 0;
            if (!name.Equals(_config.HostName, StringComparison.OrdinalIgnoreCase) && !_config.HostGuests.Contains(name, StringComparer.OrdinalIgnoreCase))
            {
                _config.HostGuests.Add(name);
                _config.Save();
                BuildGuests();
            }
        }
        if (changed)
        {
            BuildKnocks();
        }
    }

    private void BuildKnocks()
    {
        HostKnocks.Children.Clear();
        foreach (string name in _knocking)
        {
            var row = new WrapPanel { Margin = new Thickness(0, 0, 0, 10) };
            row.Children.Add(new TextBlock
            {
                Text = $"{name} est à la porte.", Style = (Style)FindResource("Hint"), FontSize = (double)FindResource("TxBody"),
                VerticalAlignment = VerticalAlignment.Center, Margin = new Thickness(0, 0, 14, 0),
            });
            var yes = new Button { Content = "Laisser entrer", Style = (Style)FindResource("Wax"), Margin = new Thickness(0, 0, 8, 0), Padding = new Thickness(14, 6, 14, 6) };
            yes.Click += (_, _) =>
            {
                _knocking.Remove(name);
                BuildKnocks();
                _server.Send("whitelist add " + name); // la réponse du serveur l'inscrit parmi les invités
                SetStatus($"{name} peut entrer : dites-lui de cliquer de nouveau sur « Rejoindre ».", 0);
            };
            var no = new Button { Content = "Ignorer", Style = (Style)FindResource("Ghost"), Padding = new Thickness(12, 6, 12, 6) };
            no.Click += (_, _) =>
            {
                _knocking.Remove(name);
                BuildKnocks();
            };
            row.Children.Add(yes);
            row.Children.Add(no);
            HostKnocks.Children.Add(row);
        }
        HostKnocks.Visibility = _knocking.Count > 0 ? Visibility.Visible : Visibility.Collapsed;
    }

    // ------------------------------------------------------------------
    // Le joueur : son micro, sa qualité
    // ------------------------------------------------------------------
    /// <summary>
    /// Avant d'ouvrir le jeu : Windows laisse-t-il Minecraft entendre le micro ? Faux si le joueur part le régler. La
    /// question n'est pas reposée à qui a choisi de jouer sans.
    /// </summary>
    private bool MicrophoneReady()
    {
        var state = Microphone.Check();
        if (state == Microphone.State.Ready)
        {
            if (_config.PlayWithoutMic)
            {
                _config.PlayWithoutMic = false;
                _config.Save();
            }
            return true;
        }
        if (_config.PlayWithoutMic)
        {
            return true;
        }
        bool blocked = state == Microphone.State.Blocked;
        var answer = MessageBox.Show(this, blocked
                ? "Windows empêche les jeux d'utiliser votre micro : vous entendriez les autres, mais personne ne vous entendrait.\n\n"
                    + "Ouvrir le réglage de Windows ? Autorisez l'accès au micro, y compris pour les applications de bureau, puis revenez ici.\n\n"
                    + "Non : jouer sans micro."
                : "Aucun micro n'est branché : vous entendriez les autres, mais personne ne vous entendrait.\n\n"
                    + "Le brancher maintenant ? Revenez ensuite cliquer sur « Rejoindre ».\n\nNon : jouer sans micro.",
            "Votre micro", MessageBoxButton.YesNo, MessageBoxImage.Question);
        if (answer != MessageBoxResult.Yes)
        {
            _config.PlayWithoutMic = true;
            _config.Save();
            return true;
        }
        if (blocked)
        {
            OpenInBrowser(Microphone.SettingsPage);
        }
        SetStatus(blocked ? "Autorisez le micro dans Windows, puis cliquez sur « Rejoindre »." : "Branchez votre micro, puis cliquez sur « Rejoindre ».", 0);
        return false;
    }

    /// <summary>
    /// Une fois, pour les joueurs d'avant la 0.18 : la qualité choisie ici n'arrivait jamais au jeu, Minecraft reposant à
    /// chaque ouverture son propre préréglage. Elle est réécrite, cette fois pour de bon.
    /// </summary>
    private void RepairQuality()
    {
        if (_config.QualityApplied)
        {
            return;
        }
        if (_config.Quality.Length > 0 && Profile.NewestOptions() != null)
        {
            var p = Preset(_config.Quality);
            _config.Minecraft.RenderDistance = p.Render;
            _config.Minecraft.MaxFps = p.Fps;
            foreach (string dir in new[] { Profile.Dir }.Concat(Profile.GameDirs.Where(System.IO.Directory.Exists)))
            {
                Instance.ApplyValues(p.Extra, dir);
                Instance.ApplyValues(new Dictionary<string, string>
                {
                    ["renderDistance"] = p.Render.ToString(), ["maxFps"] = p.Fps.ToString(), ["graphicsPreset"] = Instance.CustomGraphics,
                }, dir);
            }
        }
        _config.QualityApplied = true;
        _config.Save();
    }
}
