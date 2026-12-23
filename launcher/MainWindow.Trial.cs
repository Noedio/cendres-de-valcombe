using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using System.Windows.Media.Animation;
using System.Windows.Shapes;

namespace Valcombe.Launcher;

/// <summary>
/// La partie d'essai : une nuit, un débat et un vote contre six joueurs joués par le launcher, avec les vraies règles et
/// les vraies touches. Elle s'ouvre d'elle-même au premier lancement, pendant que le jeu s'installe.
/// La table : le joueur est l'Astrologue, Dorian la Goule, Clémence son Mouchard ; Aurore est le vrai Templier, que
/// Dorian prétend être ; Bastien est le faux présage de l'Astrologue.
/// </summary>
public partial class MainWindow
{
    private enum Act { Welcome, Card, Night, Vision, Talk, Accuse, Vote, Verdict, SecondNight, End }

    /// <summary>Un joueur de la table, dans l'ordre des sièges en partant du voisin du joueur.</summary>
    private sealed class Seat
    {
        public required string Id, Name, Role, RoleName, Claim, Says, Note;
        public bool Evil, Alive = true, Heard;
        public Grid View = null!;
        public Image Body = null!;
        public System.Windows.Shapes.Rectangle Shadow = null!;
        public Border Tag = null!;
        public TextBlock Under = null!;
        public Image Hand = null!;
        public Point Head;
    }

    private Act _act;
    private Seat[] _table = Array.Empty<Seat>();
    private readonly List<Seat> _picked = new();
    private Seat? _accused;
    private int _mistakes;
    private bool _handUp;
    private bool _trialBusy;
    private bool _won;
    /// <summary>Change à chaque partie et à la fermeture : une scène en cours s'arrête si ce n'est plus la sienne.</summary>
    private int _trialRun;
    private Polygon _needle = null!;
    private Border _me = null!;
    private Image _myHand = null!;

    private static Seat[] NewTable() => new[]
    {
        new Seat { Id = "josephine", Name = "Joséphine", Role = "commere", RoleName = "La Commère", Claim = "Commère",
            Says = "Je suis la Commère. Cette nuit, j'ai appris que Bastien ou Aurore est le Templier.",
            Note = "le Templier, c'est Bastien ou Aurore." },
        new Seat { Id = "bastien", Name = "Bastien", Role = "sonneur", RoleName = "Le Sonneur", Claim = "Sonneur",
            Says = "Moi, c'est le Sonneur. Mon pouvoir ne commence qu'à la deuxième nuit, alors j'écoute : on a deux Templiers, ça en fait un de trop.",
            Note = "Sonneur, ne sait rien encore." },
        new Seat { Id = "dorian", Name = "Dorian", Role = "goule", RoleName = "La Goule", Claim = "Templier", Evil = true,
            Says = "Le Templier, c'est moi. Tu peux me faire confiance, je n'ai rien à cacher.",
            Note = "dit être le Templier." },
        new Seat { Id = "eloise", Name = "Éloïse", Role = "aubergiste", RoleName = "L'Aubergiste", Claim = "Aubergiste",
            Says = "Je suis l'Aubergiste : aucun mauvais n'est assis à côté d'un autre mauvais.",
            Note = "les mauvais ne sont pas voisins." },
        new Seat { Id = "clemence", Name = "Clémence", Role = "mouchard", RoleName = "Le Mouchard", Claim = "Fauconnier", Evil = true,
            Says = "Je suis le Fauconnier. Franchement, Aurore me paraît louche. Dorian, lui, est clair.",
            Note = "accuse Aurore, défend Dorian." },
        new Seat { Id = "aurore", Name = "Aurore", Role = "templier", RoleName = "Le Templier", Claim = "Templier",
            Says = "Je suis le Templier : le Démon ne peut pas me tuer. Si quelqu'un d'autre le prétend, il ment.",
            Note = "dit être le Templier." },
    };

    // ------------------------------------------------------------------
    // Ouvrir, fermer
    // ------------------------------------------------------------------
    private void OpenTrial(object sender, RoutedEventArgs e)
    {
        StartTrial();
        ShowCard();
    }

    /// <summary>Premier lancement : le jeu s'installe, autant apprendre à jouer.</summary>
    private void WelcomeNewcomer()
    {
        StartTrial();
        _act = Act.Welcome;
        TrialChapter.Text = "Bienvenue à Valcombe";
        Tell("Bienvenue", "Sept joueurs, un Démon caché parmi eux. Joue une partie d'essai pendant que ton jeu s'installe ?",
            "Deux minutes, avec les vraies règles. Tu la retrouveras sous « Apprendre en jouant ».", "Commencer", "Plus tard");
    }

    private void StartTrial()
    {
        _trialRun++;
        _trialBusy = _handUp = _won = false;
        _mistakes = 0;
        _accused = null;
        _picked.Clear();
        TrialDay.Source ??= Picture("jour.jpg");
        TrialNight.Source ??= Picture("nuit.jpg");
        TrialRoleImage.Source ??= Picture("portraits/astrologue.png");
        TrialNight.BeginAnimation(OpacityProperty, null);
        TrialNight.Opacity = 0;
        TrialNotes.Visibility = TrialRoleCard.Visibility = Visibility.Collapsed;
        TrialNotesList.Children.Clear();
        SetTable();
        TrialLayer.Visibility = Visibility.Visible;
        Dispatcher.InvokeAsync(() => TrialMain.Focus(), System.Windows.Threading.DispatcherPriority.Input);
    }

    private void CloseTrial(object sender, RoutedEventArgs e)
    {
        _trialRun++;
        TrialLayer.Visibility = Visibility.Collapsed;
        TrialStage.Children.Clear();
        PlayButton.Focus();
    }

    /// <summary>Les six joueurs en arc de cercle, comme sur leurs trônes ; le joueur regarde depuis le sien.</summary>
    private void SetTable()
    {
        _table = NewTable();
        TrialStage.Children.Clear();
        double[] scale = { 1.0, 0.9, 0.84, 0.84, 0.9, 1.0 };
        double[] middle = { 470, 588, 694, 800, 906, 1026 };
        double[] feet = { 512, 486, 470, 470, 486, 512 };
        for (int i = 0; i < _table.Length; i++)
        {
            var seat = _table[i];
            double h = 384 * scale[i];
            double w = 112;
            seat.Body = Portrait("joueur-" + seat.Id, h);
            // L'image déborde de sa case : le personnage n'en occupe que le milieu.
            seat.Body.Margin = new Thickness(-100, -0.17 * h, -100, 0);
            seat.Body.RenderTransformOrigin = new Point(0.5, 1);
            seat.Body.RenderTransform = new ScaleTransform(1, 1);
            seat.Shadow = new Rectangle
            {
                Width = 0.34 * h, Height = 0.07 * h, VerticalAlignment = VerticalAlignment.Bottom, Margin = new Thickness(0, 0, 0, 0.055 * h),
                Fill = new RadialGradientBrush(Color.FromArgb(0xA0, 0, 0, 0), Color.FromArgb(0, 0, 0, 0)),
            };
            // Sous le nom, ce que le joueur annonce : la place est prise d'avance, rien ne bouge quand cela s'écrit.
            seat.Under = new TextBlock { Text = " ", FontSize = Tx("TxSmall"), FontWeight = FontWeights.Bold, HorizontalAlignment = HorizontalAlignment.Center, Visibility = Visibility.Collapsed };
            var label = new StackPanel();
            label.Children.Add(new TextBlock { Text = seat.Name, FontSize = Tx("TxBody"), FontWeight = FontWeights.Bold, HorizontalAlignment = HorizontalAlignment.Center });
            label.Children.Add(seat.Under);
            seat.Tag = new Border { Padding = new Thickness(9, 2, 9, 3), CornerRadius = new CornerRadius(3), HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Bottom, Child = label };
            seat.Hand = Portrait("main", 34);
            RenderOptions.SetBitmapScalingMode(seat.Hand, BitmapScalingMode.NearestNeighbor);
            seat.Hand.Visibility = Visibility.Collapsed;
            var column = new StackPanel();
            column.Children.Add(new Grid { Height = 46, Children = { seat.Tag } });
            column.Children.Add(seat.Body);
            Panel.SetZIndex(column, 1);
            seat.View = new Grid { Width = w, Background = Brushes.Transparent, Children = { seat.Shadow, column } };
            Paint(seat);
            seat.View.MouseLeftButtonUp += (_, _) => Touch(seat);
            seat.View.MouseEnter += (_, _) => Highlight(seat, true);
            seat.View.MouseLeave += (_, _) => Highlight(seat, false);
            double top = feet[i] - 0.80 * h - 46;
            Canvas.SetLeft(seat.View, middle[i] - w / 2);
            Canvas.SetTop(seat.View, top);
            seat.Head = new Point(middle[i], top);
            Canvas.SetLeft(seat.Hand, middle[i] - 17);
            Canvas.SetTop(seat.Hand, top - 38);
            TrialStage.Children.Add(seat.View);
            TrialStage.Children.Add(seat.Hand);
        }
        _needle = new Polygon
        {
            Points = new PointCollection { new(0, 0), new(28, 0), new(28, 6), new(22, 6), new(22, 12), new(18, 12), new(18, 18), new(10, 18), new(10, 12), new(6, 12), new(6, 6), new(0, 6) },
            Fill = (Brush)FindResource("Gold"), Visibility = Visibility.Collapsed,
        };
        _myHand = Portrait("main", 78);
        RenderOptions.SetBitmapScalingMode(_myHand, BitmapScalingMode.NearestNeighbor);
        _myHand.Visibility = Visibility.Collapsed;
        Canvas.SetLeft(_myHand, 220);
        Canvas.SetTop(_myHand, 440);
        // La place du joueur dans le cercle, montrée pendant le vote seulement.
        _me = new Border
        {
            Width = 60, Padding = new Thickness(0, 2, 0, 3), CornerRadius = new CornerRadius(3), Background = TagBack, Visibility = Visibility.Collapsed,
            Child = new TextBlock { Text = "Toi", FontSize = Tx("TxBody"), FontWeight = FontWeights.Bold, Foreground = (Brush)FindResource("Ink"), HorizontalAlignment = HorizontalAlignment.Center },
        };
        Canvas.SetLeft(_me, 229);
        Canvas.SetTop(_me, 408);
        TrialStage.Children.Add(_me);
        TrialStage.Children.Add(_needle);
        TrialStage.Children.Add(_myHand);
    }

    // ------------------------------------------------------------------
    // Le texte du bas et les boutons
    // ------------------------------------------------------------------
    private void Tell(string speaker, string text, string tip, string? main, string? other = null)
    {
        TrialSpeaker.Text = speaker;
        TrialText.Text = text;
        TrialTip.Text = tip;
        TrialTip.Visibility = tip.Length > 0 ? Visibility.Visible : Visibility.Collapsed;
        TrialMain.Content = main;
        TrialMain.Visibility = main != null ? Visibility.Visible : Visibility.Collapsed;
        TrialMain.IsEnabled = true;
        TrialOther.Content = other;
        TrialOther.Visibility = other != null ? Visibility.Visible : Visibility.Collapsed;
    }

    /// <summary>Peut-on cliquer ce joueur maintenant ?</summary>
    private bool CanTouch(Seat seat) => !_trialBusy && seat.Alive && _act is Act.Night or Act.Talk or Act.Accuse;

    private void Highlight(Seat seat, bool over)
    {
        bool on = over && CanTouch(seat);
        seat.View.Cursor = on ? Cursors.Hand : Cursors.Arrow;
        Paint(seat, on);
    }

    private void Paint(Seat seat, bool over = false)
    {
        bool chosen = _picked.Contains(seat) || ReferenceEquals(_accused, seat);
        seat.Tag.Background = chosen ? (Brush)FindResource("Gold") : over ? (Brush)FindResource("FieldLine") : TagBack;
        System.Windows.Documents.TextElement.SetForeground(seat.Tag, (Brush)FindResource(chosen ? "Shell" : "Ink"));
    }

    private static readonly Brush TagBack = Frozen(0x0D, 0x15, 0x24);

    /// <summary>Écrit sous le nom le rôle annoncé, ou le vrai à la révélation.</summary>
    private static void Announce(Seat seat, string role, Brush? color = null)
    {
        seat.Under.Text = role;
        seat.Under.Visibility = Visibility.Visible;
        if (color != null)
        {
            seat.Under.Foreground = color;
        }
    }

    private void Touch(Seat seat)
    {
        if (!CanTouch(seat))
        {
            return;
        }
        switch (_act)
        {
            case Act.Night:
                if (!_picked.Remove(seat))
                {
                    if (_picked.Count == 2)
                    {
                        var first = _picked[0];
                        _picked.RemoveAt(0);
                        Paint(first);
                    }
                    _picked.Add(seat);
                }
                Paint(seat, true);
                TrialMain.IsEnabled = _picked.Count == 2;
                break;
            case Act.Talk:
                Listen(seat);
                break;
            case Act.Accuse:
                var before = _accused;
                _accused = seat;
                if (before != null)
                {
                    Paint(before);
                }
                Paint(seat, true);
                TrialMain.IsEnabled = true;
                TrialMain.Content = "Accuser " + seat.Name;
                break;
        }
    }

    private async void TrialNext(object sender, RoutedEventArgs e)
    {
        if (_trialBusy)
        {
            return;
        }
        switch (_act)
        {
            case Act.Welcome:
                ShowCard();
                break;
            case Act.Card:
                await FallAsleepAsync();
                break;
            case Act.Night:
                ShowVision();
                break;
            case Act.Vision:
                await WakeUpAsync();
                break;
            case Act.Talk:
                GatherCouncil();
                break;
            case Act.Accuse:
                await VoteAsync();
                break;
            case Act.Vote:
                RaiseHand();
                break;
            case Act.Verdict:
                await AfterVerdictAsync();
                break;
            case Act.SecondNight:
                GatherCouncil();
                break;
            case Act.End:
                CloseTrial(sender, e);
                if (NeedsAccount && _phase == Phase.Idle)
                {
                    await ConnectAsync();
                }
                break;
        }
    }

    private void TrialSecond(object sender, RoutedEventArgs e)
    {
        if (_act == Act.Welcome)
        {
            CloseTrial(sender, e);
        }
        else if (_act == Act.End)
        {
            OpenTrial(sender, e);
        }
    }

    private void TrialKey(object sender, KeyEventArgs e)
    {
        if (TrialLayer.Visibility != Visibility.Visible)
        {
            return;
        }
        if (e.Key == Key.Escape)
        {
            CloseTrial(sender, e);
        }
        else if (e.Key == Key.H && _act == Act.Vote)
        {
            if (!e.IsRepeat)
            {
                RaiseHand();
            }
        }
        else if (e.Key == Key.K && _act is not (Act.Welcome or Act.Card or Act.End))
        {
            TrialRoleCard.Visibility = TrialRoleCard.Visibility == Visibility.Visible ? Visibility.Collapsed : Visibility.Visible;
        }
        else
        {
            return;
        }
        e.Handled = true;
    }

    // ------------------------------------------------------------------
    // Le déroulé
    // ------------------------------------------------------------------
    private void ShowCard()
    {
        _act = Act.Card;
        TrialChapter.Text = "Ton rôle";
        var flip = new ScaleTransform(1, 1);
        TrialRoleCard.RenderTransform = flip;
        TrialRoleCard.Visibility = Visibility.Visible;
        if (SystemParameters.ClientAreaAnimation)
        {
            // La carte se retourne, comme en jeu.
            flip.BeginAnimation(ScaleTransform.ScaleXProperty, new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(260)) { EasingFunction = new QuadraticEase() });
        }
        Tell("Le Conteur", "Voici ton rôle. Garde-le pour toi, ou annonce-le quand cela t'arrange.",
            "Pendant une partie, la touche K remontre ta carte. Essaie-la quand tu veux.", "J'ai compris");
    }

    private async Task FallAsleepAsync()
    {
        TrialRoleCard.Visibility = Visibility.Collapsed;
        TrialChapter.Text = "Première nuit";
        Tell("Le Conteur", "La nuit tombe. Tout le village s'endort.", "", null);
        if (!await NightAsync(true))
        {
            return;
        }
        _act = Act.Night;
        Tell("Tu te réveilles", "Clique sur deux joueurs : tu sauras si l'un d'eux est le Démon.",
            "Chaque rôle est réveillé à son tour. Les autres ne voient rien.", "Interroger les astres");
        TrialMain.IsEnabled = false;
    }

    /// <summary>La nuit tombe ou se lève. Faux si la partie d'essai a été quittée entre-temps.</summary>
    private async Task<bool> NightAsync(bool falls)
    {
        int run = _trialRun;
        _trialBusy = true;
        TrialNight.BeginAnimation(OpacityProperty, new DoubleAnimation(falls ? 1 : 0, TimeSpan.FromMilliseconds(900)));
        foreach (var seat in _table.Where(s => s.Alive))
        {
            seat.Body.Source = Picture($"portraits/joueur-{seat.Id}{(falls ? "-nuit" : "")}.png");
        }
        await Task.Delay(1100);
        if (run != _trialRun)
        {
            return false;
        }
        _trialBusy = false;
        return true;
    }

    private void ShowVision()
    {
        _act = Act.Vision;
        bool yes = _picked.Any(s => s.Id is "dorian" or "bastien");
        string names = $"{_picked[0].Name} et {_picked[1].Name}";
        AddNote("Les astres", yes ? $"oui pour {names}." : $"non pour {names}.");
        Tell("Les astres répondent " + (yes ? "oui" : "non"),
            yes ? $"{names} : l'un des deux passe pour le Démon." : $"{names} : aucun des deux n'est le Démon.",
            yes ? "Attention : un innocent, toujours le même, passe aussi pour le Démon à tes yeux. Un oui est un indice, pas une preuve."
                : "Bonne nouvelle, mais un Sbire peut encore se cacher parmi eux.", "Je me rendors");
    }

    private async Task WakeUpAsync()
    {
        foreach (var seat in _picked.ToArray())
        {
            _picked.Remove(seat);
            Paint(seat);
        }
        TrialChapter.Text = "Premier jour";
        Tell("Le Conteur", "La cloche sonne. Personne n'est mort cette nuit.", "", null);
        TrialNotes.Visibility = Visibility.Visible;
        if (!await NightAsync(false))
        {
            return;
        }
        _act = Act.Talk;
        Tell("La discussion", "Clique sur un joueur pour lui parler en privé. Écoute-les tous : l'un d'eux ment.",
            "En jeu, tout se dit de vive voix ; la touche J ouvre ton livre, avec les conversations privées et ton carnet.", "Réunir le Conseil");
        TrialMain.IsEnabled = false;
    }

    private void Listen(Seat seat)
    {
        if (!seat.Heard)
        {
            seat.Heard = true;
            Announce(seat, seat.Claim);
            AddNote(seat.Name, seat.Note);
        }
        int left = _table.Count(s => !s.Heard);
        Tell(seat.Name, seat.Says, left > 0 ? $"Encore {left} {(left == 1 ? "joueur" : "joueurs")} à écouter."
            : "Tu les as tous entendus. Deux joueurs disent être le Templier, et chaque rôle est unique.", "Réunir le Conseil");
        TrialMain.IsEnabled = left == 0;
    }

    private void AddNote(string who, string what)
    {
        var line = new TextBlock { TextWrapping = TextWrapping.Wrap, FontSize = Tx("TxSmall"), Margin = new Thickness(0, 2, 0, 0), Foreground = Frozen(0x2B, 0x20, 0x24) };
        line.Inlines.Add(new System.Windows.Documents.Run(who + " : ") { FontWeight = FontWeights.Bold });
        line.Inlines.Add(what);
        TrialNotesList.Children.Add(line);
    }

    private void GatherCouncil()
    {
        _act = Act.Accuse;
        TrialChapter.Text = "Le Conseil";
        _accused = null;
        Tell("Le Conseil", "Qui accuses-tu ? Clique sur ton suspect.",
            "En jeu, prends la plume d'accusation, vise un joueur et fais un clic droit.", "Accuser");
        TrialMain.IsEnabled = false;
    }

    private void RaiseHand()
    {
        _handUp = !_handUp;
        _myHand.Visibility = _handUp ? Visibility.Visible : Visibility.Collapsed;
        TrialMain.Content = _handUp ? "Baisser la main (H)" : "Lever la main (H)";
    }

    /// <summary>L'aiguille fait le tour du cercle à partir du voisin de l'accusé et compte les mains levées.</summary>
    private async Task VoteAsync()
    {
        int run = _trialRun;
        var accused = _accused!;
        int alive = _table.Count(s => s.Alive) + 1;
        int needed = (alive + 1) / 2;
        // Il manque toujours une main : c'est celle du joueur qui décide.
        var willing = (accused.Evil ? new[] { "josephine", "aurore", "bastien", "eloise" } : new[] { "dorian", "clemence", "bastien", "eloise", "josephine" })
            .Select(id => _table.First(s => s.Id == id)).Where(s => s.Alive && s != accused).Take(needed - 1).ToHashSet();
        _act = Act.Vote;
        _handUp = false;
        int count = 0;
        string Tally() => $"{count} {(count > 1 ? "mains" : "main")} sur les {needed} qu'il faut";
        Tell($"Le village vote contre {accused.Name}", "L'aiguille part. Lève la main avant qu'elle arrive à toi, si tu veux l'exécuter.",
            Tally(), "Lever la main (H)");
        // Les sièges : le joueur est entre le dernier et le premier. Null, c'est lui.
        var circle = new List<Seat?> { null };
        circle.AddRange(_table);
        int start = circle.IndexOf(accused);
        _needle.Visibility = _me.Visibility = Visibility.Visible;
        MoveNeedle(accused, jump: true);
        await Task.Delay(1900);
        for (int i = 1; i < circle.Count; i++)
        {
            if (run != _trialRun)
            {
                return;
            }
            var voter = circle[(start + i) % circle.Count];
            if (voter is { Alive: false })
            {
                continue;
            }
            MoveNeedle(voter, jump: false);
            await Task.Delay(voter == null ? 1300 : 850);
            if (run != _trialRun)
            {
                return;
            }
            bool up = voter == null ? _handUp : willing.Contains(voter);
            if (up)
            {
                count++;
                if (voter != null)
                {
                    voter.Hand.Visibility = Visibility.Visible;
                }
            }
            TrialTip.Text = Tally();
        }
        await Task.Delay(700);
        if (run != _trialRun)
        {
            return;
        }
        _needle.Visibility = _me.Visibility = _myHand.Visibility = Visibility.Collapsed;
        foreach (var seat in _table)
        {
            seat.Hand.Visibility = Visibility.Collapsed;
        }
        _act = Act.Verdict;
        if (count < needed)
        {
            _accused = null;
            Paint(accused);
            Tell("Le Conteur", $"{Tally()} : {accused.Name} n'est pas exécuté{(IsShe(accused) ? "e" : "")}.",
                "Ta main a manqué. Ne pas voter est aussi un choix : ici, tu peux accuser de nouveau.", "Revenir au Conseil");
            return;
        }
        accused.Alive = false;
        accused.Body.BeginAnimation(OpacityProperty, new DoubleAnimation(0.28, TimeSpan.FromMilliseconds(700)));
        _won = accused.Id == "dorian";
        if (_won)
        {
            Tell("Le Conteur", $"{Tally()} : Dorian est exécuté.", "Le Démon était-il parmi vous ? Il est temps de le savoir.", "Révéler les rôles");
            return;
        }
        _mistakes++;
        string gone = $"{Tally()} : {accused.Name} est exécuté{(IsShe(accused) ? "e" : "")}. Et la partie continue : ce n'était pas le Démon.";
        Tell("Le Conteur", gone, "Un mort reste dans la partie : il parle encore, et garde un seul vote.", _mistakes < 2 ? "La nuit tombe" : "Révéler les rôles");
    }

    private static bool IsShe(Seat seat) => seat.Id is not ("bastien" or "dorian");

    private void MoveNeedle(Seat? seat, bool jump)
    {
        double x = seat != null ? seat.Head.X - 14 : 245;
        double y = seat != null ? seat.Head.Y - 62 : 384;
        void Go(DependencyProperty property, double to)
        {
            double from = (double)_needle.GetValue(property);
            _needle.BeginAnimation(property, jump || double.IsNaN(from) ? new DoubleAnimation(to, to, TimeSpan.Zero)
                : new DoubleAnimation(from, to, TimeSpan.FromMilliseconds(380)) { EasingFunction = new QuadraticEase { EasingMode = EasingMode.EaseInOut } });
        }
        Go(Canvas.LeftProperty, x);
        Go(Canvas.TopProperty, y);
    }

    private async Task AfterVerdictAsync()
    {
        if (_accused == null)
        {
            GatherCouncil();
            return;
        }
        var executed = _accused;
        _accused = null;
        Paint(executed);
        if (_won || _mistakes >= 2)
        {
            await RevealAsync();
            return;
        }
        TrialChapter.Text = "Deuxième nuit";
        Tell("Le Conteur", "La nuit tombe. Cette fois, la Goule choisit une victime.", "", null);
        if (!await NightAsync(true))
        {
            return;
        }
        var victim = _table.First(s => s.Id == (executed.Id == "eloise" ? "josephine" : "eloise"));
        victim.Alive = false;
        Tell("Le Conteur", "Le jour se lève…", "", null);
        if (!await NightAsync(false))
        {
            return;
        }
        victim.Body.BeginAnimation(OpacityProperty, new DoubleAnimation(0.28, TimeSpan.FromMilliseconds(500)));
        _act = Act.SecondNight;
        TrialChapter.Text = "Deuxième jour";
        AddNote("Cette nuit", $"{victim.Name} est morte.");
        Tell("Le Conteur", $"{victim.Name} est morte cette nuit : le Démon court toujours.",
            "Relis ton carnet. Deux joueurs disent être le Templier, et Joséphine n'a pas parlé de Dorian.", "Réunir le Conseil");
    }

    /// <summary>La fin : chacun se montre sous les traits de son rôle, comme sur la place du village.</summary>
    private async Task RevealAsync()
    {
        int run = _trialRun;
        _trialBusy = true;
        TrialChapter.Text = "La révélation";
        Tell("Le Conteur", "Que chacun se montre…", "", null);
        foreach (var seat in _table)
        {
            var flip = (ScaleTransform)seat.Body.RenderTransform;
            flip.BeginAnimation(ScaleTransform.ScaleXProperty, new DoubleAnimation(1, 0, TimeSpan.FromMilliseconds(140)));
            await Task.Delay(150);
            if (run != _trialRun)
            {
                return;
            }
            seat.Body.Source = Picture($"portraits/{seat.Role}.png");
            seat.Body.BeginAnimation(OpacityProperty, new DoubleAnimation(1, TimeSpan.Zero));
            Announce(seat, seat.RoleName, seat.Evil ? EvilSide : GoodSide);
            flip.BeginAnimation(ScaleTransform.ScaleXProperty, new DoubleAnimation(0, 1, TimeSpan.FromMilliseconds(180)));
            await Task.Delay(260);
            if (run != _trialRun)
            {
                return;
            }
        }
        _trialBusy = false;
        _act = Act.End;
        Tell(_won ? "Le bien l'emporte" : "Le mal l'emporte",
            _won ? "Dorian était la Goule. Il se disait Templier, mais la Commère ne parlait que de Bastien et d'Aurore : il mentait."
                : "La Goule, c'était Dorian. Il se disait Templier, mais la Commère ne parlait que de Bastien et d'Aurore : il mentait.",
            "Le reste s'apprend à table : chaque partie change les rôles, et ce sont tes amis qui mentent.",
            NeedsAccount ? "Me connecter" : "Terminer", "Rejouer");
    }

    // ------------------------------------------------------------------
    // Captures : l'essai joué d'un bout à l'autre, qui échoue si une scène ne mène pas à la suivante
    // ------------------------------------------------------------------
    private async Task CaptureTrialAsync(string dir)
    {
        async Task Until(Act scene)
        {
            for (int i = 0; i < 200 && (_act != scene || _trialBusy); i++)
            {
                await Task.Delay(100);
            }
            if (_act != scene)
            {
                throw new InvalidOperationException($"La partie d'essai est restée à « {_act} » au lieu de « {scene} ».");
            }
            await Task.Delay(250);
        }
        void Press() => TrialNext(this, new RoutedEventArgs());
        Seat Of(string id) => _table.First(s => s.Id == id);

        WelcomeNewcomer();
        await Task.Delay(300);
        await SnapshotAsync(dir, "Essai-1-bienvenue");
        Press();
        await Task.Delay(500);
        await SnapshotAsync(dir, "Essai-2-carte");
        Press();
        await Until(Act.Night);
        Touch(Of("dorian"));
        Touch(Of("eloise"));
        await SnapshotAsync(dir, "Essai-3-nuit");
        Press();
        Press();
        await Until(Act.Talk);
        foreach (var seat in _table)
        {
            Touch(seat);
        }
        await SnapshotAsync(dir, "Essai-4-discussion");
        // Une erreur d'abord : exécuter Aurore mène à une deuxième nuit.
        Press();
        Touch(Of("aurore"));
        Press();
        RaiseHand();
        await Until(Act.Verdict);
        Press();
        await Until(Act.SecondNight);
        await SnapshotAsync(dir, "Essai-5-deuxieme-jour");
        Press();
        Touch(Of("dorian"));
        Press();
        RaiseHand();
        await Task.Delay(4200);
        await SnapshotAsync(dir, "Essai-6-vote");
        await Until(Act.Verdict);
        if (!_won)
        {
            throw new InvalidOperationException("La partie d'essai ne reconnaît pas la victoire.");
        }
        Press();
        await Until(Act.End);
        await SnapshotAsync(dir, "Essai-7-revelation");
        CloseTrial(this, new RoutedEventArgs());
    }
}
