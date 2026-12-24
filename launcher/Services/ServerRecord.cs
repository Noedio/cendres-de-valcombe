using System.Runtime.InteropServices;

namespace Valcombe.Launcher.Services;

/// <summary>
/// L'emplacement réel d'un serveur donné par un nom sans port : beaucoup d'hébergeurs l'annoncent dans le DNS
/// (enregistrement SRV « _minecraft._tcp »). Minecraft le suit tout seul ; sans cela, le launcher dirait « fermé » d'un
/// serveur ouvert.
/// </summary>
internal static class ServerRecord
{
    private const ushort TypeSrv = 33;
    private const int FreeRecordList = 1;

    [DllImport("dnsapi.dll", EntryPoint = "DnsQuery_W", CharSet = CharSet.Unicode)]
    private static extern int DnsQuery(string name, ushort type, uint options, IntPtr extra, out IntPtr results, IntPtr reserved);

    [DllImport("dnsapi.dll")]
    private static extern void DnsRecordListFree(IntPtr list, int freeType);

    /// <summary>La machine et le port annoncés pour ce nom, ou null.</summary>
    public static (string Host, int Port)? Find(string host)
    {
        IntPtr list = IntPtr.Zero;
        try
        {
            if (DnsQuery("_minecraft._tcp." + host, TypeSrv, 0, IntPtr.Zero, out list, IntPtr.Zero) != 0)
            {
                return null;
            }
            // DNS_RECORDW : suivant, nom, type (2), taille (2), drapeaux (4), durée (4), réservé (4), puis les données SRV :
            // cible, priorité (2), poids (2), port (2).
            int data = 2 * IntPtr.Size + 16;
            for (IntPtr r = list; r != IntPtr.Zero; r = Marshal.ReadIntPtr(r))
            {
                if ((ushort)Marshal.ReadInt16(r, 2 * IntPtr.Size) != TypeSrv)
                {
                    continue;
                }
                string target = (Marshal.PtrToStringUni(Marshal.ReadIntPtr(r, data)) ?? "").TrimEnd('.');
                int port = (ushort)Marshal.ReadInt16(r, data + IntPtr.Size + 4);
                if (target.Length > 0 && port > 0)
                {
                    return (target, port);
                }
            }
            return null;
        }
        catch (Exception ex) when (ex is DllNotFoundException or EntryPointNotFoundException)
        {
            return null;
        }
        finally
        {
            if (list != IntPtr.Zero)
            {
                DnsRecordListFree(list, FreeRecordList);
            }
        }
    }
}
