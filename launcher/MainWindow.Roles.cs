using System.Reflection;
using System.Text.Json;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;

namespace Valcombe.Launcher;

/// <summary>Les rôles du jeu : l'étagère de la page « Les rôles », la fiche de celui qu'on choisit, et ceux du carnet.</summary>
public partial class MainWindow
{
    /// <summary>Un rôle, tel que l'écrit Assets/roles.json (tiré de TUTORIEL.md).</summary>
    private sealed record RoleSheet(string Id, string Nom, string Type, string Pouvoir, string Conseil);

    private static readonly Lazy<RoleSheet[]> Roles = new(() =>
    {
        using var file = Assembly.GetExecutingAssembly().GetManifestResourceStream("roles.json")!;
        return JsonSerializer.Deserialize<RoleSheet[]>(file, new JsonSerializerOptions(JsonSerializerDefaults.Web))!;
    });

    private static readonly (string Type, string Title)[] Families =
    {
        ("Citadin", "Citadins"), ("Étranger", "Étrangers"), ("Sbire", "Sbires"), ("Démon", "Démon"), ("Voyageur", "Voyageur"),
    };

    private static readonly SolidColorBrush GoodSide = Frozen(0x7F, 0xB4, 0xF5);
    private static readonly SolidColorBrush EvilSide = Frozen(0xFF, 0x8A, 0x80);

    private static SolidColorBrush Frozen(byte r, byte g, byte b)
    {
        var brush = new SolidColorBrush(Color.FromRgb(r, g, b));
        brush.Freeze();
        return brush;
    }

    private static Image Portrait(string id, double height)
    {
        var image = new Image { Source = Picture($"portraits/{id}.png"), Height = height };
        RenderOptions.SetBitmapScalingMode(image, BitmapScalingMode.HighQuality);
        return image;
    }

    /// <summary>Remplit l'étagère à la première visite.</summary>
    private void ShowRoles()
    {
        if (RolesShelf.Children.Count > 0)
        {
            return;
        }
        foreach (var (type, title) in Families)
        {
            RolesShelf.Children.Add(new TextBlock { Text = title, Style = (Style)FindResource("H2"), Margin = new Thickness(6, 4, 0, 4) });
            var row = new WrapPanel { Margin = new Thickness(0, 0, 0, 14) };
            foreach (var role in Roles.Value.Where(r => r.Type == type))
            {
                var content = new StackPanel { Width = 92 };
                content.Children.Add(Portrait(role.Id, 104));
                content.Children.Add(new TextBlock { Text = role.Nom, TextAlignment = TextAlignment.Center, FontSize = Tx("TxSmall"), Margin = new Thickness(0, 2, 0, 0) });
                var pick = new RadioButton { Content = content, GroupName = "role", Style = (Style)FindResource("RolePick") };
                pick.Checked += (_, _) => ShowRole(role);
                row.Children.Add(pick);
                if (role.Id == "goule")
                {
                    pick.IsChecked = true;
                }
            }
            RolesShelf.Children.Add(row);
        }
    }

    private void ShowRole(RoleSheet role)
    {
        bool evil = role.Type is "Sbire" or "Démon";
        RoleImage.Source = Picture($"portraits/{role.Id}.png");
        RoleName.Text = role.Nom;
        RoleType.Text = role.Type == "Voyageur" ? "Camp choisi par le Conteur" : $"{role.Type}, camp du {(evil ? "mal" : "bien")}";
        RoleType.Foreground = role.Type == "Voyageur" ? (Brush)FindResource("Gold") : evil ? EvilSide : GoodSide;
        RolePower.Text = role.Pouvoir;
        RoleAdvice.Text = role.Conseil;
    }

    /// <summary>Les rôles du carnet, en personnages ; un rôle créé dans un Atelier n'a que son nom.</summary>
    private void ShowPlayedRoles(IEnumerable<(string Name, int Times)> played)
    {
        CarnetPortraits.Children.Clear();
        foreach (var (name, times) in played)
        {
            var tile = new StackPanel { Width = 116, Margin = new Thickness(0, 0, 8, 8) };
            var known = Roles.Value.FirstOrDefault(r => r.Nom == name);
            tile.Children.Add(known != null ? Portrait(known.Id, 120) : new Border { Height = 120 });
            tile.Children.Add(new TextBlock { Text = name, TextAlignment = TextAlignment.Center, TextTrimming = TextTrimming.CharacterEllipsis, FontWeight = FontWeights.Bold, FontSize = Tx("TxSmall"), Foreground = (Brush)FindResource("Ink") });
            tile.Children.Add(new TextBlock { Text = times == 1 ? "une fois" : $"{times} fois", TextAlignment = TextAlignment.Center, FontSize = Tx("TxSmall"), Foreground = (Brush)FindResource("Ash") });
            CarnetPortraits.Children.Add(tile);
        }
    }
}
