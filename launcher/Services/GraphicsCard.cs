using Microsoft.Win32;

namespace Valcombe.Launcher.Services;

/// <summary>La mémoire de la carte graphique, telle que son pilote l'a inscrite dans Windows.</summary>
public static class GraphicsCard
{
    /// <summary>En Mo, pour la mieux dotée des cartes de ce PC ; 0 si aucun pilote ne le dit.</summary>
    public static long MemoryMb()
    {
        long best = 0;
        try
        {
            using var cards = Registry.LocalMachine.OpenSubKey(@"SYSTEM\CurrentControlSet\Control\Class\{4d36e968-e325-11ce-bfc1-08002be10318}");
            foreach (string name in cards?.GetSubKeyNames().Where(n => n.All(char.IsAsciiDigit)) ?? Enumerable.Empty<string>())
            {
                using var card = cards!.OpenSubKey(name);
                long bytes = card?.GetValue("HardwareInformation.qwMemorySize") switch
                {
                    long l => l,
                    byte[] { Length: 8 } b => BitConverter.ToInt64(b),
                    _ => 0,
                };
                best = Math.Max(best, bytes / 1024 / 1024);
            }
        }
        catch (Exception)
        {
            // registre illisible : la mémoire du PC suffit pour choisir
        }
        return best;
    }
}
