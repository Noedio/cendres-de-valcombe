using System.Security.Cryptography;
using System.Text;

// Signature des versions des Cendres de Valcombe (ECDSA P-256, SHA-256).
//
// Le launcher n'installe un manifeste (valcombe-pack.json) que s'il est accompagné de sa signature
// (valcombe-pack.json.sig) faite avec la clé privée de l'auteur ; la clé publique est écrite dans le launcher
// (launcher/Services/UpdateSignature.cs). Prendre la main sur la page GitHub des versions ne suffit donc plus à
// installer du code chez les joueurs.
//
//   dotnet run --project tools/signer -- cle            crée la paire de clés (une seule fois)
//   dotnet run --project tools/signer -- publique       affiche la clé publique (à écrire dans le launcher)
//   dotnet run --project tools/signer -- signer <f>     écrit <f>.sig
//   dotnet run --project tools/signer -- verifier <f>   vérifie <f>.sig avec la clé publique
//
// La clé privée vit hors du dépôt : %USERPROFILE%\.valcombe\cle-privee.pem (pas dans %APPDATA%, que le Python du
// Microsoft Store cache aux programmes qu'il lance), ou le fichier désigné par la
// variable d'environnement VALCOMBE_CLE_PUBLICATION. Perdue, plus aucune mise à jour ne passe : gardez-en une copie.

static string KeyFile()
{
    string? env = Environment.GetEnvironmentVariable("VALCOMBE_CLE_PUBLICATION");
    if (!string.IsNullOrWhiteSpace(env))
    {
        return env;
    }
    return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".valcombe", "cle-privee.pem");
}

static ECDsa LoadKey()
{
    string f = KeyFile();
    if (!File.Exists(f))
    {
        throw new InvalidOperationException($"Clé de publication introuvable ({f}). Créez-la une fois : dotnet run --project tools/signer -- cle");
    }
    var key = ECDsa.Create();
    key.ImportFromPem(File.ReadAllText(f));
    return key;
}

static string PublicOf(ECDsa key) => Convert.ToBase64String(key.ExportSubjectPublicKeyInfo());

try
{
    string cmd = args.Length > 0 ? args[0] : "";
    switch (cmd)
    {
        case "cle":
        {
            string f = KeyFile();
            if (File.Exists(f))
            {
                throw new InvalidOperationException($"Une clé existe déjà ({f}) : elle n'est jamais remplacée (les launchers ne reconnaîtraient plus vos versions).");
            }
            Directory.CreateDirectory(Path.GetDirectoryName(f)!);
            using var key = ECDsa.Create(ECCurve.NamedCurves.nistP256);
            File.WriteAllText(f, key.ExportPkcs8PrivateKeyPem(), Encoding.ASCII);
            Console.WriteLine($"Clé privée : {f} (gardez-en une copie hors de ce PC ; ne la mettez jamais dans le dépôt)");
            Console.WriteLine($"Clé publique : {PublicOf(key)}");
            return 0;
        }
        case "publique":
        {
            using var key = LoadKey();
            Console.WriteLine(PublicOf(key));
            return 0;
        }
        case "signer" when args.Length == 2:
        {
            using var key = LoadKey();
            byte[] data = File.ReadAllBytes(args[1]);
            byte[] sig = key.SignData(data, HashAlgorithmName.SHA256);
            File.WriteAllText(args[1] + ".sig", Convert.ToBase64String(sig), Encoding.ASCII);
            Console.WriteLine($"Signé : {args[1]}.sig");
            return 0;
        }
        case "verifier" when args.Length == 2:
        {
            using var key = LoadKey();
            byte[] data = File.ReadAllBytes(args[1]);
            byte[] sig = Convert.FromBase64String(File.ReadAllText(args[1] + ".sig").Trim());
            bool ok = key.VerifyData(data, sig, HashAlgorithmName.SHA256);
            Console.WriteLine(ok ? "Signature valable." : "Signature FAUSSE.");
            return ok ? 0 : 1;
        }
        default:
            Console.Error.WriteLine("Usage : cle | publique | signer <fichier> | verifier <fichier>");
            return 2;
    }
}
catch (Exception e) when (e is InvalidOperationException or IOException or CryptographicException or FormatException)
{
    Console.Error.WriteLine(e.Message);
    return 1;
}
