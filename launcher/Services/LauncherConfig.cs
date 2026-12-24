using System.IO;
using System.Text.Json;
using System.Text.Json.Serialization;
using Valcombe.Launcher.Services.Admin;

namespace Valcombe.Launcher.Services;

/// <summary>Réglages Minecraft appliqués à l'instance (fichier options.txt).</summary>
public sealed class MinecraftOptions
{
    public int RenderDistance { get; set; } = 10;
    public int GuiScale { get; set; } = 0;
    public bool Fullscreen { get; set; }
    public int MaxFps { get; set; } = 120;
    public int Fov { get; set; } = 70;
    public int MasterVolume { get; set; } = 100;
    public string Language { get; set; } = "fr_fr";
}

/// <summary>Un serveur enregistré par le joueur.</summary>
public sealed class SavedServer
{
    public string Name { get; set; } = "";
    public string Address { get; set; } = "";
}

/// <summary>Réglages du launcher, enregistrés à côté de l'exe (mode portable).</summary>
public sealed class LauncherConfig
{
    /// <summary>Dépôt GitHub qui publie les versions du mod (« propriétaire/nom »).</summary>
    public string Repository { get; set; } = "Noedio/cendres-de-valcombe";
    /// <summary>Adresse du serveur ; vide = celle annoncée par la version publiée.</summary>
    public string Server { get; set; } = "";
    /// <summary>Autres serveurs enregistrés (le serveur annoncé par la version publiée est toujours proposé).</summary>
    public List<SavedServer> Servers { get; set; } = new();
    /// <summary>ID de l'application Azure « Valcombe Launcher », validée par Microsoft (identifiant public).</summary>
    public const string DefaultClientId = "572985ad-7515-4b67-838c-2361d2c33adc";

    /// <summary>ID d'application Azure : active la connexion intégrée et notre moteur (vide = celui de Valcombe).</summary>
    public string MicrosoftClientId { get; set; } = DefaultClientId;
    public int MaxMemoryMb { get; set; } = 4096;
    public bool CloseOnLaunch { get; set; } = true;
    /// <summary>Raccourcis dans le menu Démarrer et sur le Bureau (le launcher est portable).</summary>
    public bool Shortcuts { get; set; } = true;
    /// <summary>Le raccourci du Bureau a déjà été créé une fois (on ne le recrée pas s'il a été supprimé).</summary>
    public bool DesktopShortcutDone { get; set; }
    /// <summary>Aucun réglage enregistré sur ce PC : c'est le premier lancement.</summary>
    [JsonIgnore] public bool IsNew { get; private init; }
    /// <summary>Pseudo du compte connecté, pour l'afficher sans rien demander à personne.</summary>
    public string AccountName { get; set; } = "";
    /// <summary>Adresse de son apparence, pour montrer sa tête à côté de son pseudo.</summary>
    public string AccountSkin { get; set; } = "";
    /// <summary>Qualité choisie : « petite », « equilibre » ou « haute » ; vide, des réglages faits à la main.</summary>
    public string Quality { get; set; } = "";
    /// <summary>Textures haute définition (pack 64x) pour tout le jeu.</summary>
    public bool HdTextures { get; set; } = true;
    /// <summary>Ombres, lumières et eau réalistes (shaders) : demande une carte graphique récente.</summary>
    public bool Shaders { get; set; } = true;
    /// <summary>Le joueur a choisi de jouer sans micro : on ne lui en reparle pas.</summary>
    public bool PlayWithoutMic { get; set; }
    /// <summary>La qualité choisie avant la 0.18 a été réécrite dans le jeu (voir RepairQuality).</summary>
    public bool QualityApplied { get; set; }
    // --- Héberger sur ce PC ---
    /// <summary>L'hôte a lu et accepté le contrat de Minecraft (obligatoire pour démarrer un serveur).</summary>
    public bool HostEulaAccepted { get; set; }
    public int HostPort { get; set; } = 25565;
    public int HostMemoryMb { get; set; } = 3072;
    /// <summary>Seuls les invités de la liste peuvent entrer.</summary>
    public bool HostGuestsOnly { get; set; } = true;
    public List<string> HostGuests { get; set; } = new();
    /// <summary>Les ports (« jeu/vocal ») déjà autorisés dans le pare-feu de Windows, et ceux que l'hôte a refusés.</summary>
    public string HostFirewall { get; set; } = "";
    public string HostFirewallRefused { get; set; } = "";
    /// <summary>Pseudo Minecraft de l'hôte (il devient opérateur du serveur) ; rempli à la connexion.</summary>
    public string HostName { get; set; } = "";

    // --- Page Serveur ---
    /// <summary>Serveurs distants à administrer depuis ce PC (clé d'administration chiffrée avec DPAPI).</summary>
    public List<RemoteServer> RemoteServers { get; set; } = new();
    /// <summary>Serveur choisi en dernier sur la page Serveur : « local » (ce PC) ou l'identifiant d'un serveur distant.</summary>
    public string AdminTarget { get; set; } = "local";

    /// <summary>Braises animées sur le fond du launcher.</summary>
    public bool Embers { get; set; } = true;
    public string Accent { get; set; } = "Lie-de-vin";
    public string Background { get; set; } = "Parchemin";
    public MinecraftOptions Minecraft { get; set; } = new();

    private static readonly JsonSerializerOptions Json = new()
    {
        WriteIndented = true,
        DefaultIgnoreCondition = JsonIgnoreCondition.Never,
    };

    private static string BackupFile => Paths.ConfigFile + ".bak";

    /// <summary>
    /// Les réglages enregistrés. Un fichier abîmé est mis de côté (« .illisible ») et la copie de l'avant-dernier
    /// enregistrement (« .bak ») prend le relais ; sans elle, on repart des réglages par défaut.
    /// </summary>
    public static LauncherConfig Load()
    {
        if (!File.Exists(Paths.ConfigFile))
        {
            return Read(BackupFile) ?? new LauncherConfig { IsNew = true };
        }
        var cfg = Read(Paths.ConfigFile);
        if (cfg != null)
        {
            return cfg;
        }
        try
        {
            // Déplacé, pas copié : le démarrage suivant ne le remet pas de côté une seconde fois.
            File.Move(Paths.ConfigFile, Paths.ConfigFile + $".illisible-{DateTime.Now:yyyyMMdd-HHmmss}", overwrite: true);
        }
        catch (Exception)
        {
            // tant pis pour la copie : les réglages de secours comptent plus
        }
        CrashReport.Log("Réglages du launcher illisibles : " + (File.Exists(BackupFile) ? "copie de secours reprise." : "réglages par défaut."));
        return Read(BackupFile) ?? new LauncherConfig();
    }

    private static LauncherConfig? Read(string file)
    {
        try
        {
            if (!File.Exists(file))
            {
                return null;
            }
            var cfg = JsonSerializer.Deserialize<LauncherConfig>(File.ReadAllText(file), Json);
            if (cfg == null)
            {
                return null;
            }
            // Les launchers 0.2.0 ont enregistré un champ vide : on passe à la connexion intégrée.
            if (string.IsNullOrWhiteSpace(cfg.MicrosoftClientId))
            {
                cfg.MicrosoftClientId = DefaultClientId;
            }
            return cfg;
        }
        catch (Exception)
        {
            return null;
        }
    }

    /// <summary>
    /// Enregistre d'un coup : le texte est écrit à côté puis prend la place de l'ancien, gardé en « .bak ». Une
    /// coupure en plein enregistrement laisse l'ancien fichier entier.
    /// </summary>
    public void Save()
    {
        Directory.CreateDirectory(Paths.DataDir);
        string tmp = Paths.ConfigFile + ".tmp";
        using (var f = new FileStream(tmp, FileMode.Create, FileAccess.Write, FileShare.None))
        using (var w = new StreamWriter(f))
        {
            w.Write(JsonSerializer.Serialize(this, Json));
            w.Flush();
            f.Flush(flushToDisk: true);
        }
        if (File.Exists(Paths.ConfigFile) && Read(Paths.ConfigFile) != null)
        {
            File.Copy(Paths.ConfigFile, BackupFile, overwrite: true);
        }
        File.Move(tmp, Paths.ConfigFile, overwrite: true);
    }
}
