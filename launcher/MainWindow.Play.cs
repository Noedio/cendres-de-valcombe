using System.Diagnostics;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using Valcombe.Launcher.Services;

namespace Valcombe.Launcher;

/// <summary>
/// Jouer : ce qu'il manque encore au joueur (un compte, un serveur, le jeu), le gros bouton qui mène à l'étape
/// suivante, la connexion, les invitations et le lancement. Le jeu se prépare en arrière-plan dès l'ouverture : au
/// moment de jouer, il ne reste qu'à le lancer.
/// </summary>
public partial class MainWindow
{
    private enum Phase { Idle, Updating, SigningIn, Waiting, Launching, InGame }

    private Phase _phase = Phase.Idle;
    /// <summary>La préparation du jeu en cours ou finie, et la version qu'elle a préparée.</summary>
    private Task? _preparing;
    private Engine.Plan? _plan;
    private string? _readyTag;
    /// <summary>Le dernier mot de la préparation, montré à l'étape « Le jeu ».</summary>
    private string _prepareText = "";

    private const string CopyRefused = "Windows n'a pas voulu copier : un autre programme tient le presse-papiers. Réessayez.";

    /// <summary>Copie dans le presse-papiers ; faux si un autre programme le tient.</summary>
    private static bool Copy(string text)
    {
        try
        {
            Clipboard.SetDataObject(text, true);
            return true;
        }
        catch (System.Runtime.InteropServices.ExternalException)
        {
            return false;
        }
    }

    // ------------------------------------------------------------------
    // Le gros bouton et les étapes de l'accueil
    // ------------------------------------------------------------------
    private bool NeedsAccount => _captureDir != null ? _config.AccountName.Length == 0 : !MicrosoftAuth.HasSavedAccount;

    private bool GameReady => _release != null && _readyTag == _release.Tag;

    /// <summary>Le nom du serveur choisi, tel que l'hôte l'a écrit dans son invitation ; à défaut, son adresse.</summary>
    private string PlaceName => _config.Servers.FirstOrDefault(x => x.Address == ServerAddress)?.Name ?? ServerAddress;

    private void SetPhase(Phase phase)
    {
        bool game = phase == Phase.InGame || _phase == Phase.InGame;
        _phase = phase;
        RefreshPlayButton();
        if (game)
        {
            RestartEmbers();
        }
    }

    private void RefreshPlayButton()
    {
        bool noServer = string.IsNullOrWhiteSpace(ServerAddress);
        PlayButton.Content = _phase switch
        {
            Phase.Updating => "Mise à jour…",
            Phase.SigningIn => "Connexion…",
            Phase.Waiting => "Préparation…",
            Phase.Launching => "Ouverture…",
            Phase.InGame => "En jeu",
            _ => _captureDir != null ? "Rejoindre" : NeedsAccount ? "Se connecter" : noServer ? "Choisir le serveur" : "Rejoindre",
        };
        PlayButton.IsEnabled = _phase == Phase.Idle;
        PlayButton.ToolTip = _captureDir != null ? null
            : NeedsAccount ? "Une seule fois : votre compte Microsoft, sur la page de Microsoft."
            : noServer ? "L'invitation de votre hôte, ou l'adresse d'un serveur." : $"Lance le jeu et vous emmène chez {PlaceName}.";
        RefreshSteps(_captureDir == null && NeedsAccount, _captureDir == null && noServer, _captureDir == null && !GameReady);
    }

    /// <summary>Tant qu'il manque un compte ou un serveur, l'accueil le dit à la place des nouvelles.</summary>
    private void RefreshSteps(bool needsAccount, bool needsServer, bool needsGame)
    {
        bool show = needsAccount || needsServer;
        StepsCard.Visibility = show ? Visibility.Visible : Visibility.Collapsed;
        WhereCard.Visibility = needsServer ? Visibility.Collapsed : Visibility.Visible;
        MarkStep(Step1Ring, Step1Mark, "1", !needsAccount);
        MarkStep(Step2Ring, Step2Mark, "2", !needsServer);
        MarkStep(Step3Ring, Step3Mark, "3", !needsGame);
        Step1Text.Text = needsAccount ? "Celui avec lequel vous avez acheté le jeu. Une seule fois."
            : _config.AccountName.Length > 0 ? $"Connecté : {_config.AccountName}." : "Connecté.";
        Step2Text.Text = needsServer ? "L'invitation de votre hôte, ou l'adresse d'un serveur. C'est vous qui recevez ? Ouvrez « Héberger »."
            : $"Chez {PlaceName}.";
        Step3Text.Text = !needsGame ? "Installé." : _prepareText.Length > 0 ? _prepareText
            : "Il s'installe tout seul, sans toucher à votre Minecraft habituel.";
    }

    private void MarkStep(Border ring, TextBlock mark, string number, bool done)
    {
        ring.BorderBrush = mark.Foreground = (Brush)FindResource(done ? "Good" : "Gold");
        mark.Text = done ? "✓" : number;
    }

    private async void PlayNext(object sender, RoutedEventArgs e)
    {
        if (NeedsAccount)
        {
            await ConnectAsync(); // le bouton dit ensuite la suite : jouer
            return;
        }
        if (string.IsNullOrWhiteSpace(ServerAddress))
        {
            OpenInvite(sender, e);
            return;
        }
        await PlayAsync();
    }

    // ------------------------------------------------------------------
    // Le compte
    // ------------------------------------------------------------------
    private void RefreshAccount()
    {
        bool connected = !NeedsAccount;
        string name = _config.AccountName;
        // Sans compte, le gros bouton le demande déjà : pas de second bouton pour la même chose.
        AccountChip.Visibility = connected ? Visibility.Visible : Visibility.Collapsed;
        AccountShort.Text = name.Length > 0 ? name : "Mon compte";
        _ = ShowHeadAsync();
        AccountText.Text = !connected ? "Connectez votre compte Minecraft" : name.Length > 0 ? $"Bonjour, {name}" : "Votre compte est connecté";
        SignInButton.Content = connected ? "Changer de compte" : "Se connecter";
        SignInButton.Style = (Style)FindResource(connected ? "Ghost" : "Wax");
        SignOutButton.Visibility = connected ? Visibility.Visible : Visibility.Collapsed;
        RefreshPlayButton();
    }

    private string _shownSkin = "";

    /// <summary>La tête du joueur à côté de son pseudo, découpée dans son apparence. Sans réponse, le pseudo suffit.</summary>
    private async Task ShowHeadAsync()
    {
        string skin = _config.AccountSkin;
        AccountHead.Visibility = skin.Length > 0 && skin == _shownSkin ? Visibility.Visible : Visibility.Collapsed;
        if (skin.Length == 0 || skin == _shownSkin)
        {
            return;
        }
        try
        {
            byte[] png = await Http.Client.GetByteArrayAsync(skin);
            var whole = System.Windows.Media.Imaging.BitmapFrame.Create(new MemoryStream(png),
                System.Windows.Media.Imaging.BitmapCreateOptions.None, System.Windows.Media.Imaging.BitmapCacheOption.OnLoad);
            // Le visage, puis la seconde couche (cheveux, chapeau) par-dessus.
            var face = new DrawingGroup();
            RenderOptions.SetBitmapScalingMode(face, BitmapScalingMode.NearestNeighbor);
            foreach (int x in new[] { 8, 40 })
            {
                face.Children.Add(new ImageDrawing(new System.Windows.Media.Imaging.CroppedBitmap(whole, new Int32Rect(x, 8, 8, 8)), new Rect(0, 0, 8, 8)));
            }
            AccountHead.Source = new DrawingImage(face);
            AccountHead.Visibility = Visibility.Visible;
            _shownSkin = skin;
        }
        catch (Exception ex) when (ex is System.Net.Http.HttpRequestException or TaskCanceledException or IOException or NotSupportedException or ArgumentException)
        {
            // le pseudo suffit
        }
    }

    private void Remember(MinecraftAccount account)
    {
        RememberHost(account);
        if (_config.AccountName != account.Name || _config.AccountSkin != account.Skin)
        {
            _config.AccountName = account.Name;
            _config.AccountSkin = account.Skin;
            _config.Save();
        }
        RefreshAccount();
    }

    private void OpenAccount(object sender, RoutedEventArgs e) => ShowPage("Settings");

    private async void ManageAccount(object sender, RoutedEventArgs e)
    {
        if (_phase == Phase.Idle)
        {
            await ConnectAsync();
        }
    }

    private void SignOut(object sender, RoutedEventArgs e)
    {
        if (_phase != Phase.Idle)
        {
            return;
        }
        MicrosoftAuth.SignOut();
        _config.AccountName = _config.AccountSkin = "";
        _config.Save();
        RefreshAccount();
        SetStatus("Compte déconnecté de ce PC.", 0);
    }

    /// <summary>Demande la connexion, quoi qu'il y ait déjà ; l'ancien compte reste tant que le nouveau n'est pas là.</summary>
    private async Task ConnectAsync()
    {
        SetPhase(Phase.SigningIn);
        try
        {
            if (await AskSignInAsync() is { } account)
            {
                Remember(account);
                SetStatus($"Bienvenue, {account.Name}.", 0);
            }
        }
        finally
        {
            SetPhase(Phase.Idle);
        }
    }

    /// <summary>Le choix du joueur dans le volet de connexion : « retry », « code » ou « cancel ».</summary>
    private TaskCompletionSource<string>? _signInChoice;
    private string _signInUrl = "";
    private bool _signInFailed;

    /// <summary>
    /// Le volet de connexion. D'abord par le navigateur, qui revient tout seul ; par un code si Microsoft ou le joueur
    /// le préfère. Une erreur se lit dans le volet, avec de quoi réessayer. Null si le joueur renonce.
    /// </summary>
    private async Task<MinecraftAccount?> AskSignInAsync()
    {
        var auth = new MicrosoftAuth(_config.MicrosoftClientId);
        bool byCode = false;
        ShowOverlay(SignInCard);
        try
        {
            while (true)
            {
                using var stop = new CancellationTokenSource();
                _signInChoice = new TaskCompletionSource<string>(TaskCreationOptions.RunContinuationsAsynchronously);
                ShowSignInWait(byCode);
                var work = byCode ? auth.SignInAsync(ShowSignInCode, stop.Token)
                    : auth.SignInWithBrowserAsync(url => Dispatcher.Invoke(() => ShowSignInPage(url)), stop.Token);
                string choice;
                if (await Task.WhenAny(work, _signInChoice.Task) == work)
                {
                    try
                    {
                        var account = await work;
                        Activate(); // le joueur est encore dans son navigateur
                        return account;
                    }
                    catch (MicrosoftAuth.BrowserRefusedException)
                    {
                        CrashReport.Log("Connexion : l'adresse http://localhost n'est pas déclarée sur la fiche Azure, passage par un code.");
                        byCode = true;
                        continue;
                    }
                    catch (Exception ex)
                    {
                        CrashReport.Log("Connexion : " + ex);
                        ShowSignInError(Errors.Plain(ex), byCode);
                        choice = await _signInChoice.Task;
                    }
                }
                else
                {
                    choice = await _signInChoice.Task;
                    stop.Cancel();
                    _ = work.ContinueWith(t => t.Exception, TaskScheduler.Default); // abandonnée : son issue ne compte plus
                }
                if (choice == "cancel")
                {
                    return null;
                }
                byCode |= choice == "code";
            }
        }
        finally
        {
            _signInChoice = null;
            HideOverlay();
        }
    }

    private void ShowSignInWait(bool byCode)
    {
        _signInFailed = false;
        _signInUrl = "";
        SignInTitle.Text = "Un instant…";
        SignInText.Text = "Le launcher prévient Microsoft.";
        SignInMain.Visibility = CodeBox.Visibility = Visibility.Collapsed;
        SignInOther.Visibility = byCode ? Visibility.Collapsed : Visibility.Visible;
    }

    private void ShowSignInPage(string url)
    {
        SignInTitle.Text = "Votre navigateur s'est ouvert";
        SignInText.Text = "Choisissez-y le compte Microsoft avec lequel vous avez acheté Minecraft. Vous reviendrez ici tout seul.";
        OpenSignInPage(url);
    }

    private void ShowSignInCode(MicrosoftAuth.DeviceCode code)
    {
        SignInTitle.Text = "Saisissez ce code chez Microsoft";
        CodeBox.Text = code.UserCode;
        CodeBox.Visibility = Visibility.Visible;
        SignInText.Text = (Copy(code.UserCode) ? "Il est déjà copié : collez-le" : "Recopiez-le")
            + $" sur la page qui s'ouvre ({code.VerificationUri}), choisissez votre compte, puis revenez ici.";
        OpenSignInPage(code.VerificationUri);
    }

    private void OpenSignInPage(string url)
    {
        _signInUrl = url;
        SignInMain.Content = "Rouvrir la page";
        SignInMain.Visibility = Visibility.Visible;
        OpenInBrowser(url);
    }

    private void ShowSignInError(string message, bool byCode)
    {
        _signInFailed = true;
        SignInTitle.Text = "La connexion n'a pas abouti";
        SignInText.Text = message;
        CodeBox.Visibility = Visibility.Collapsed;
        SignInMain.Content = "Réessayer";
        SignInMain.Visibility = Visibility.Visible;
        SignInOther.Visibility = byCode ? Visibility.Collapsed : Visibility.Visible;
    }

    private void SignInMainClick(object sender, RoutedEventArgs e)
    {
        if (_signInFailed)
        {
            _signInChoice?.TrySetResult("retry");
        }
        else if (_signInUrl.Length > 0)
        {
            OpenInBrowser(_signInUrl);
        }
    }

    private void SignInWithCode(object sender, RoutedEventArgs e) => _signInChoice?.TrySetResult("code");

    private void SignInCancel(object sender, RoutedEventArgs e) => _signInChoice?.TrySetResult("cancel");

    // ------------------------------------------------------------------
    // Les volets (connexion, invitation)
    // ------------------------------------------------------------------
    private void ShowOverlay(Border card)
    {
        SignInCard.Visibility = ReferenceEquals(card, SignInCard) ? Visibility.Visible : Visibility.Collapsed;
        NewsCard.Visibility = ReferenceEquals(card, NewsCard) ? Visibility.Visible : Visibility.Collapsed;
        InviteCard.Visibility = ReferenceEquals(card, InviteCard) ? Visibility.Visible : Visibility.Collapsed;
        Overlay.Visibility = Visibility.Visible;
        // Le clavier suit : sinon Entrée appuierait encore sur le bouton de la page du dessous.
        Dispatcher.InvokeAsync(() => card.MoveFocus(new TraversalRequest(FocusNavigationDirection.First)),
            System.Windows.Threading.DispatcherPriority.Input);
    }

    private void OpenNews(object sender, RoutedEventArgs e) => ShowOverlay(NewsCard);

    private void HideOverlay() => Overlay.Visibility = Visibility.Collapsed;

    private void OverlayKey(object sender, KeyEventArgs e)
    {
        if (e.Key != Key.Escape)
        {
            return;
        }
        e.Handled = true;
        if (SignInCard.Visibility == Visibility.Visible)
        {
            _signInChoice?.TrySetResult("cancel");
        }
        else
        {
            HideOverlay();
        }
    }

    // ------------------------------------------------------------------
    // Invitations
    // ------------------------------------------------------------------
    /// <summary>Le dernier lien proposé (ou copié par l'hôte lui-même) : on ne le propose pas deux fois.</summary>
    private string? _offeredLink;

    private static string ClipboardText()
    {
        try
        {
            return Clipboard.ContainsText() ? Clipboard.GetText() : "";
        }
        catch (System.Runtime.InteropServices.ExternalException)
        {
            return ""; // tenu par un autre programme : comme s'il était vide
        }
    }

    /// <summary>« J'ai une invitation » : le volet, déjà rempli si le message est copié.</summary>
    private void OpenInvite(object sender, RoutedEventArgs e)
    {
        string text = ClipboardText();
        ShowInvite(Invitation.Parse(text) != null ? text.Trim() : "");
    }

    private void ShowInvite(string text)
    {
        InviteNameBox.Text = "";
        InviteBox.Text = text;
        InviteChanged(this, null);
        ShowOverlay(InviteCard);
    }

    /// <summary>Le joueur revient avec un message d'invitation copié : le launcher le lui propose de lui-même, une fois.</summary>
    private void OfferCopiedInvitation()
    {
        if (_captureDir != null || !IsLoaded || TrialLayer.Visibility == Visibility.Visible || Overlay.Visibility == Visibility.Visible || _phase != Phase.Idle)
        {
            return;
        }
        string text = ClipboardText();
        if (!text.Contains("valcombe://", StringComparison.OrdinalIgnoreCase) || Invitation.Parse(text) is not { } invitation
            || invitation.Link == _offeredLink || _config.Servers.Any(x => x.Address == invitation.Address))
        {
            return;
        }
        _offeredLink = invitation.Link;
        ShowInvite(text.Trim());
    }

    private void InviteChanged(object sender, TextChangedEventArgs? e)
    {
        var invitation = Invitation.Parse(InviteBox.Text);
        InviteAccept.IsEnabled = invitation != null;
        // Une adresse nue ne dit pas son nom : au joueur de lui en donner un, s'il veut la reconnaître dans sa liste.
        InviteNamePanel.Visibility = invitation != null && invitation.Name == invitation.Address ? Visibility.Visible : Visibility.Collapsed;
        InviteFound.Text = invitation == null
            ? InviteBox.Text.Trim().Length == 0 ? "" : "Ni invitation ni adresse ici. Une adresse ressemble à jeu.exemple.fr ou 203.0.113.7:25570."
            : (invitation.Name == invitation.Address ? $"Serveur : {invitation.Address}." : $"Chez {invitation.Name}, à l'adresse {invitation.Address}.")
                + " Ne rejoignez que le serveur de quelqu'un que vous connaissez.";
    }

    private void InviteCancel(object sender, RoutedEventArgs e) => HideOverlay();

    /// <summary>Le joueur a donné son accord dans le volet : un lien peut venir de n'importe qui.</summary>
    private void InviteAccepted(object sender, RoutedEventArgs e)
    {
        if (Invitation.Parse(InviteBox.Text) is not { } invitation)
        {
            return;
        }
        HideOverlay();
        _offeredLink = invitation.Link;
        if (invitation.Name == invitation.Address)
        {
            invitation = invitation.Named(InviteNameBox.Text);
        }
        bool official = invitation.Address == _release?.Manifest.Server;
        if (!official)
        {
            // Le même hôte sous un autre nom : c'est le nom le plus récent qui compte, pas une adresse nue.
            var saved = _config.Servers.FirstOrDefault(x => x.Address == invitation.Address);
            if (saved == null)
            {
                _config.Servers.Add(new SavedServer { Name = invitation.Name, Address = invitation.Address });
            }
            else if (invitation.Name != invitation.Address)
            {
                saved.Name = invitation.Name;
            }
        }
        _config.Server = official ? "" : invitation.Address; // vide : celui de la version publiée, déjà dans la liste
        _config.Save();
        RefreshServerPicker();
        UpdateServerText();
        ShowPage("Home");
        SetStatus($"C'est noté : le gros bouton vous emmène chez {PlaceName}.", 0);
    }

    /// <summary>Une invitation reçue par un lien : montrée, jamais acceptée sans le joueur.</summary>
    private void AcceptInvitation(Invitation invitation)
    {
        if (WindowState == WindowState.Minimized)
        {
            WindowState = WindowState.Normal;
        }
        Activate();
        ShowInvite(invitation.Link);
    }

    // ------------------------------------------------------------------
    // Préparer le jeu
    // ------------------------------------------------------------------
    /// <summary>Prépare le jeu, ou attend la préparation déjà en cours ; rien à faire si la version est déjà prête.</summary>
    private Task EnsureReadyAsync()
    {
        if (_preparing is { IsCompleted: false })
        {
            return _preparing;
        }
        return GameReady && _plan != null ? Task.CompletedTask : _preparing = PrepareAsync();
    }

    private async Task PrepareInBackgroundAsync()
    {
        try
        {
            await EnsureReadyAsync();
            if (_phase == Phase.Idle)
            {
                SetStatus("Tout est prêt.", 0);
            }
        }
        catch (Exception ex)
        {
            CrashReport.Log("Préparation du jeu : " + ex);
            if (_phase == Phase.Idle)
            {
                SetStatus($"Le jeu n'est pas encore prêt : {Errors.Plain(ex)}. Nouvel essai quand vous jouerez.", 0);
            }
        }
        RefreshPlayButton();
    }

    /// <summary>Minecraft, Java, Fabric, les mods et les packs de la version publiée, vérifiés, hors du fil de l'interface.</summary>
    private async Task PrepareAsync()
    {
        var release = _release ?? throw new InvalidOperationException("Version introuvable : vérifiez votre connexion à Internet.");
        var progress = new Progress<(string, double)>(p => ShowPreparation(p.Item1, p.Item2));
        ShowPreparation("Vérification du jeu…", 0);
        try
        {
            _plan = await Task.Run(async () =>
            {
                var plan = await Engine.PrepareAsync(release.Manifest.Minecraft, release.Manifest.Loader);
                await Engine.DownloadAsync(plan, progress);
                await Instance.SyncEngineAsync(release, progress);
                return plan;
            });
            await ApplySettingsAsync(release, progress);
            _readyTag = release.Tag;
            ShowVersions();
        }
        finally
        {
            _prepareText = "";
            SetStatus("", 0);
        }
    }

    /// <summary>Les réglages du joueur et les packs choisis (HD, shaders) : refait à chaque lancement, vite.</summary>
    private async Task ApplySettingsAsync(Release release, IProgress<(string, double)> progress)
    {
        bool first = Profile.NewestOptions() == null;
        await Task.Run(async () =>
        {
            Instance.PrepareOptions(_config.Minecraft, Engine.GameDir);
            if (first && _config.Quality.Length > 0)
            {
                Instance.ApplyValues(Preset(_config.Quality).Extra, Engine.GameDir);
            }
            await Instance.SyncExtrasAsync(release, Engine.GameDir, _config, progress);
            Engine.SaveChecked();
        });
    }

    private void ShowPreparation(string text, double part)
    {
        if (_preparing is { IsCompleted: true } && _phase == Phase.Idle)
        {
            return; // un dernier message arrivé après la fin
        }
        _prepareText = text;
        Step3Text.Text = text;
        if (_phase != Phase.Launching)
        {
            SetStatus(text, part);
        }
    }

    private async void RepairInstall(object sender, RoutedEventArgs e)
    {
        if (_phase != Phase.Idle || _preparing is { IsCompleted: false })
        {
            SetStatus("Attendez la fin de ce qui est en cours (le jeu, ou sa préparation), puis réparez.", 0);
            return;
        }
        RepairButton.IsEnabled = false;
        try
        {
            Instance.Repair();
            _readyTag = null;
            _plan = null;
            if (_release == null)
            {
                await RefreshReleaseAsync(); // prépare le jeu de lui-même
                return;
            }
            await EnsureReadyAsync();
            SetStatus("Le jeu est réparé : chaque fichier a été vérifié.", 0);
        }
        catch (Exception ex)
        {
            SetStatus("Réparation impossible : " + Errors.Plain(ex), 0);
        }
        finally
        {
            RepairButton.IsEnabled = true;
            RefreshPlayButton();
        }
    }

    // ------------------------------------------------------------------
    // Lancer le jeu
    // ------------------------------------------------------------------
    private async Task PlayAsync()
    {
        if (_phase != Phase.Idle)
        {
            return;
        }
        string address = _playAddress ?? ServerAddress;
        _playAddress = null;
        try
        {
            SetPhase(Phase.Waiting);
            if (_release == null)
            {
                await RefreshReleaseAsync();
                if (_release == null)
                {
                    return; // la raison est déjà affichée
                }
                SetPhase(Phase.Waiting);
            }
            // Le compte pendant que le jeu finit de se préparer : l'un n'attend pas l'autre.
            var ready = EnsureReadyAsync();
            var account = await new MicrosoftAuth(_config.MicrosoftClientId).RefreshAsync(CancellationToken.None);
            if (account == null)
            {
                SetPhase(Phase.SigningIn);
                account = await AskSignInAsync();
                if (account == null)
                {
                    _ = ready.ContinueWith(t => t.Exception, TaskScheduler.Default);
                    SetStatus("Connexion annulée.", 0);
                    return;
                }
                SetPhase(Phase.Waiting);
            }
            Remember(account);
            await ready;
            while (!GameReady)
            {
                await EnsureReadyAsync(); // la version a changé pendant la préparation
            }
            await ApplySettingsAsync(_release, new Progress<(string, double)>(p => ShowPreparation(p.Item1, p.Item2)));
            if (!MicrophoneReady())
            {
                return;
            }
            SetPhase(Phase.Launching);
            SetStatus("Minecraft s'ouvre : comptez jusqu'à une minute la première fois…", 1);
            var game = Engine.Launch(_plan!, Engine.BuildArguments(_plan!, account, _config.MicrosoftClientId, _config.MaxMemoryMb, address));
            await FollowGameAsync(game);
        }
        catch (Exception ex)
        {
            CrashReport.Log("Lancement : " + ex);
            SetStatus("Le jeu n'a pas pu se lancer : " + Errors.Plain(ex), 0);
        }
        finally
        {
            SetPhase(Phase.Idle);
            RefreshAccount();
        }
    }

    /// <summary>
    /// Suit le jeu : le launcher reste là jusqu'à ce que la fenêtre de Minecraft soit ouverte (sans quoi on croit que
    /// rien ne se passe et on reclique), puis se ferme ou attend la fin de la partie.
    /// </summary>
    private async Task FollowGameAsync(Process game)
    {
        var clock = Stopwatch.StartNew();
        while (!game.HasExited && clock.Elapsed < TimeSpan.FromMinutes(2))
        {
            game.Refresh();
            if (game.MainWindowHandle != IntPtr.Zero)
            {
                break;
            }
            await Task.Delay(500);
        }
        if (!game.HasExited)
        {
            if (CloseAfterLaunch)
            {
                await Task.Delay(1000);
                Close();
                return;
            }
            SetPhase(Phase.InGame);
            SetStatus("Bonne partie !", 0);
            await game.WaitForExitAsync();
        }
        Profile.Sync(); // les réglages faits pendant la partie partent dans le profil
        SetStatus(game.ExitCode == 0 ? "À la prochaine soirée !" : "Le jeu s'est arrêté brutalement.", 0);
        if (game.ExitCode != 0
            && MessageBox.Show(this, "Le jeu s'est arrêté brutalement. Préparer un rapport de plantage à envoyer à l'hôte ?",
                "Les Cendres de Valcombe", MessageBoxButton.YesNo, MessageBoxImage.Warning) == MessageBoxResult.Yes)
        {
            MakeCrashReport(this, new RoutedEventArgs());
        }
    }

    // ------------------------------------------------------------------
    // Captures : ce que voit un nouveau venu
    // ------------------------------------------------------------------
    private async Task CaptureStartAsync(string dir)
    {
        ShowPage("Home");
        PlayButton.Content = "Se connecter";
        ShowMotd("");
        _prepareText = "Téléchargement du jeu : 1 850 / 4 210 fichiers (12,4 Mo/s)";
        RefreshSteps(needsAccount: true, needsServer: true, needsGame: true);
        SetStatus(_prepareText, 0.44);
        await Task.Delay(450);
        await SnapshotAsync(dir, "Home-premiere-fois");
        ShowOverlay(SignInCard);
        ShowSignInWait(byCode: false);
        SignInTitle.Text = "Votre navigateur s'est ouvert";
        SignInText.Text = "Choisissez-y le compte Microsoft avec lequel vous avez acheté Minecraft. Vous reviendrez ici tout seul.";
        SignInMain.Content = "Rouvrir la page";
        SignInMain.Visibility = Visibility.Visible;
        await Task.Delay(250);
        await SnapshotAsync(dir, "Connexion");
        ShowSignInError("Ce compte Microsoft ne possède pas Minecraft Java Edition.", byCode: false);
        await Task.Delay(150);
        await SnapshotAsync(dir, "Connexion-erreur");
        ShowInvite(new Invitation("Léa", "lea.exemple.fr").Message);
        if (!InviteAccept.IsEnabled)
        {
            throw new InvalidOperationException("Une invitation valable n'est pas reconnue.");
        }
        await Task.Delay(250);
        await SnapshotAsync(dir, "Invitation");
        ShowInvite("203.0.113.7 : 25570");
        InviteNameBox.Text = "Serveur du vendredi";
        if (!InviteAccept.IsEnabled || InviteNamePanel.Visibility != Visibility.Visible)
        {
            throw new InvalidOperationException("Une adresse de serveur n'est pas reconnue.");
        }
        await Task.Delay(250);
        await SnapshotAsync(dir, "Adresse");
        HideOverlay();
        SetStatus("", 0);
        _config.HostEulaAccepted = false;
        _captureHost = LocalServer.State.Stopped;
        ShowPage("Host");
        await Task.Delay(300);
        await SnapshotAsync(dir, "Host-premiere-fois");
        _config.HostEulaAccepted = true;
        _captureHost = LocalServer.State.Running;
        RefreshHost();
        _knocking.AddRange(new[] { "Lea_du_38", "Tom" });
        BuildKnocks();
        await Task.Delay(150);
        await SnapshotAsync(dir, "Host-a-la-porte");
        _knocking.Clear();
        BuildKnocks();
        HostAway.IsExpanded = true;
        await Task.Delay(150);
        HostAway.BringIntoView();
        await Task.Delay(150);
        await SnapshotAsync(dir, "Host-ailleurs");
        HostAway.IsExpanded = false;
        ShowMotd("Prochaine soirée : vendredi 21 h\n5 inscrits au salon · « Le Bal masqué »");
        _prepareText = "";
        _config.AccountName = "Yoann";
        SetStatus("Tout est prêt.", 0);
        RefreshPlayButton();
        RefreshAccount();
    }
}
