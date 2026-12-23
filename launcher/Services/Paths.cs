using System.IO;

namespace Valcombe.Launcher.Services;

/// <summary>Tout est rangé à côté de l'exe : le launcher reste portable (clé USB, dossier partagé…).</summary>
public static class Paths
{
    public static string ExeDir => AppContext.BaseDirectory;
    public static string DataDir => Path.Combine(ExeDir, "ValcombeData");
    public static string ConfigFile => Path.Combine(DataDir, "launcher.json");
    public static string CacheDir => Path.Combine(DataDir, "cache");
    /// <summary>Dossier de jeu des premiers launchers, qui passaient par Prism : on y reprend encore les réglages du joueur.</summary>
    public static string OldGameDir => Path.Combine(DataDir, "prism", "instances", "valcombe", "minecraft");
}
