using System.ComponentModel;
using System.IO;
using System.Net.Http;
using System.Net.Sockets;
using System.Text.Json;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Les erreurs du système dites en phrases de joueur : .NET répond en anglais technique (« The process cannot access
/// the file... »), le launcher dit ce qui se passe et quoi faire. Les erreurs déjà écrites en français par le launcher
/// ou par le serveur (AdminException, messages des parcours) passent telles quelles. Le détail d'origine reste dans
/// launcher.log quand l'appelant l'y écrit.
/// </summary>
public static class Errors
{
    private static readonly System.Reflection.Assembly Self = typeof(Errors).Assembly;

    public static string Plain(Exception ex)
    {
        // Une faute du code lui-même (référence nulle, mauvais indice...) : .NET l'écrit en anglais, même dans le launcher.
        if (ex is NullReferenceException or InvalidCastException or IndexOutOfRangeException
            or System.Collections.Generic.KeyNotFoundException or DivideByZeroException)
        {
            return "le launcher a rencontré une erreur interne : relancez-le, et si cela revient, envoyez le fichier launcher.log";
        }
        // Levée par le launcher lui-même : son message est déjà en français et plus précis qu'une traduction. S'il
        // recopie le message anglais d'une erreur du système (« Connexion SSH impossible : No such host is known »),
        // cette partie est traduite à son tour.
        if (ex.GetType().Assembly == Self || ex.TargetSite?.DeclaringType?.Assembly == Self)
        {
            var inner = ex.InnerException;
            if (inner != null && inner.GetType().Assembly != Self && inner.TargetSite?.DeclaringType?.Assembly != Self
                && !string.IsNullOrEmpty(inner.Message) && ex.Message.Contains(inner.Message))
            {
                return ex.Message.Replace(inner.Message, Plain(inner));
            }
            return ex.Message;
        }
        switch (ex)
        {
            case HttpRequestException http when http.StatusCode != null:
                return $"le serveur a répondu par une erreur (code {(int)http.StatusCode.Value}) : réessayez dans un moment";
            case HttpRequestException http when http.InnerException is IOException or SocketException:
                return "la connexion a été coupée : vérifiez la connexion Internet, puis réessayez";
            case HttpRequestException:
                return "la connexion a échoué : Internet coupé, ou serveur injoignable pour le moment";
            case TaskCanceledException or TimeoutException:
                return "le délai d'attente est dépassé : la connexion est trop lente ou le serveur ne répond pas";
            case OperationCanceledException:
                return "l'opération a été interrompue avant la fin : réessayez";
            case SocketException:
                return "le réseau a refusé la connexion : Internet coupé, pare-feu, ou adresse du serveur erronée";
            case UnauthorizedAccessException:
                return "Windows refuse l'accès à un fichier ou à un dossier (droits du dossier, ou antivirus)";
            case PathTooLongException:
                return "le chemin du dossier est trop long : rangez Valcombe dans un dossier plus court";
            case FileNotFoundException or DirectoryNotFoundException:
                return "un fichier attendu est introuvable (supprimé, ou mis en quarantaine par un antivirus)";
            case IOException io when (io.HResult & 0xFFFF) is 0x20 or 0x21:
                return "un fichier est utilisé par un autre programme (le jeu encore ouvert, ou un antivirus) : fermez-le et réessayez";
            case IOException io when (io.HResult & 0xFFFF) is 0x70 or 0x27:
                return "le disque est plein : libérez de la place, puis réessayez";
            case IOException:
                return "la lecture ou l'écriture d'un fichier a échoué (disque, antivirus ou dossier synchronisé)";
            case Win32Exception:
                return "Windows a refusé de lancer un programme (antivirus, ou fichier abîmé)";
            case JsonException or InvalidDataException or FormatException:
                return "un fichier reçu ou enregistré est illisible (téléchargement abîmé ?) : réessayez";
            default:
                return ex.Message;
        }
    }
}
