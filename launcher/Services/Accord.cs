namespace Valcombe.Launcher.Services;

/// <summary>Accords du français : « 1 joueur », « 3 joueurs », 0 et 1 comptés au singulier.</summary>
public static class Accord
{
    /// <summary>Le nombre suivi de la forme qui convient : N(2, "joueur connecté", "joueurs connectés").</summary>
    public static string N(long n, string one, string many) => n + " " + Pl(n, one, many);

    /// <summary>La forme seule, au singulier pour 0 et 1.</summary>
    public static string Pl(long n, string one, string many) => n <= 1 ? one : many;
}
