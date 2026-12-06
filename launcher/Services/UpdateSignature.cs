using System.Security.Cryptography;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Signature des versions publiées : le manifeste (valcombe-pack.json) n'est lu que s'il est accompagné de
/// valcombe-pack.json.sig, signé avec la clé privée de l'auteur (ECDSA P-256, SHA-256 ; outil tools/signer,
/// appelé par tools/publier.py). Le manifeste porte les empreintes de tout ce qui s'installe (mods, launcher) :
/// le signer suffit à tout protéger. Quelqu'un qui prendrait la main sur la page GitHub des versions, ou qui
/// changerait le dépôt dans les réglages, ne peut donc plus rien faire installer.
/// </summary>
public static class UpdateSignature
{
    /// <summary>Clé publique de l'auteur (SubjectPublicKeyInfo en base64 : dotnet run --project tools/signer -- publique).</summary>
    public const string PublicKey =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEezcBmNB77Mu56uQ3HKB4cjLlxZeJoVkmIsMfCc9pefu0PFnMCzsLTCSZDS51+DjCES5B69vhVQc5JECzBGLo7g==";

    /// <summary>La signature (base64, telle que dans le fichier .sig) est-elle celle de l'auteur pour ces octets ?</summary>
    public static bool IsValid(byte[] data, string? signature)
    {
        if (string.IsNullOrWhiteSpace(signature))
        {
            return false;
        }
        try
        {
            using var key = ECDsa.Create();
            key.ImportSubjectPublicKeyInfo(Convert.FromBase64String(PublicKey), out _);
            return key.VerifyData(data, Convert.FromBase64String(signature.Trim()), HashAlgorithmName.SHA256);
        }
        catch (Exception e) when (e is FormatException or CryptographicException)
        {
            return false;
        }
    }
}
