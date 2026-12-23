using System.IO;
using System.Net.Http;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace Valcombe.Launcher.Services;

/// <summary>Un mod à installer dans l'instance.</summary>
public sealed class PackMod
{
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    [JsonPropertyName("filename")] public string FileName { get; set; } = "";
    /// <summary>Adresse de téléchargement, ou « asset:nom » pour un fichier joint à la version GitHub.</summary>
    [JsonPropertyName("url")] public string Url { get; set; } = "";
    [JsonPropertyName("sha512")] public string Sha512 { get; set; } = "";
    [JsonPropertyName("size")] public long Size { get; set; }
    /// <summary>Pour les « extras » : dossier du jeu (resourcepacks, shaderpacks).</summary>
    [JsonPropertyName("folder")] public string Folder { get; set; } = "";
    /// <summary>Pour les « extras » : réglage qui les active (« hd » : textures, « shaders » : ombres et lumières).</summary>
    [JsonPropertyName("group")] public string Group { get; set; } = "";
    /// <summary>« client » : mod graphique des joueurs, jamais installé sur un serveur ; « both » : partout ; vide : non précisé.</summary>
    [JsonPropertyName("side")] public string Side { get; set; } = "";
}

public sealed class NewsItem
{
    [JsonPropertyName("date")] public string Date { get; set; } = "";
    [JsonPropertyName("title")] public string Title { get; set; } = "";
    [JsonPropertyName("text")] public string Text { get; set; } = "";
}

/// <summary>Launcher annoncé par la version publiée (mise à jour automatique).</summary>
public sealed class LauncherInfo
{
    [JsonPropertyName("version")] public string Version { get; set; } = "";
    [JsonPropertyName("filename")] public string FileName { get; set; } = "ValcombeLauncher.exe";
    [JsonPropertyName("sha512")] public string Sha512 { get; set; } = "";
    [JsonPropertyName("size")] public long Size { get; set; }
}

/// <summary>Manifeste joint à chaque version : versions de jeu, mods, serveur, nouvelles.</summary>
public sealed class PackManifest
{
    [JsonPropertyName("version")] public string Version { get; set; } = "";
    /// <summary>Étiquette GitHub de la version (« v0.15.0 ») : les fichiers joints se téléchargent par elle.</summary>
    [JsonPropertyName("tag")] public string Tag { get; set; } = "";
    /// <summary>Notes de la version (Markdown), pour l'accueil du launcher sans passer par l'API GitHub.</summary>
    [JsonPropertyName("notes")] public string? Notes { get; set; }
    [JsonPropertyName("minecraft")] public string Minecraft { get; set; } = "";
    [JsonPropertyName("loader")] public string Loader { get; set; } = "";
    [JsonPropertyName("server")] public string Server { get; set; } = "";
    [JsonPropertyName("mods")] public List<PackMod> Mods { get; set; } = new();
    /// <summary>Packs de textures et de shaders (hors du dossier mods, ignorés des anciens launchers).</summary>
    [JsonPropertyName("extras")] public List<PackMod> Extras { get; set; } = new();
    [JsonPropertyName("news")] public List<NewsItem> News { get; set; } = new();
    [JsonPropertyName("launcher")] public LauncherInfo? Launcher { get; set; }
}

/// <summary>La dernière version publiée sur GitHub et son manifeste.</summary>
public sealed record Release(string Tag, string Notes, Dictionary<string, string> Assets, PackManifest Manifest);

public static class Releases
{
    public const string ManifestName = "valcombe-pack.json";
    public const string SignatureName = ManifestName + ".sig";

    private sealed class GhRelease
    {
        [JsonPropertyName("tag_name")] public string Tag { get; set; } = "";
        [JsonPropertyName("body")] public string? Body { get; set; }
    }

    /// <summary>
    /// La dernière version publiée. Lue par les liens de téléchargement directs de GitHub
    /// (releases/latest/download), qui ne comptent pas dans la limite de l'API (60 requêtes par heure et par
    /// adresse, vite atteinte par une soirée derrière une même box) ; l'API ne sert qu'en secours, pour trouver le
    /// numéro de la dernière version si ces liens ne répondent pas. Dans les deux cas, le manifeste n'est accepté
    /// que signé par l'auteur (<see cref="UpdateSignature"/>).
    /// </summary>
    public static async Task<Release> LatestAsync(string repository, CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(repository) || !repository.Contains('/'))
        {
            throw new InvalidOperationException("Indiquez le dépôt GitHub du mod dans les Réglages (propriétaire/nom).");
        }
        string repo = repository.Trim();
        string latest = $"https://github.com/{repo}/releases/latest/download/";
        byte[] manifestBytes;
        string? signature;
        string? apiNotes = null;
        string? apiTag = null;
        try
        {
            manifestBytes = await Http.Client.GetByteArrayAsync(latest + ManifestName, ct);
            signature = await TryGetStringAsync(latest + SignatureName, ct);
        }
        catch (HttpRequestException)
        {
            // Secours : l'API donne le numéro de la dernière version, les fichiers viennent ensuite par leur lien direct.
            string json = await Http.Client.GetStringAsync($"https://api.github.com/repos/{repo}/releases/latest", ct);
            var rel = JsonSerializer.Deserialize<GhRelease>(json) ?? throw new InvalidOperationException("Réponse GitHub illisible.");
            apiTag = rel.Tag;
            apiNotes = rel.Body;
            string byTag = $"https://github.com/{repo}/releases/download/{Uri.EscapeDataString(rel.Tag)}/";
            manifestBytes = await Http.Client.GetByteArrayAsync(byTag + ManifestName, ct);
            signature = await TryGetStringAsync(byTag + SignatureName, ct);
        }
        if (!UpdateSignature.IsValid(manifestBytes, signature))
        {
            throw new InvalidOperationException(signature == null
                ? "La dernière version publiée n'est pas signée par l'auteur de Valcombe : rien n'est installé. "
                    + "Vérifiez le dépôt dans les Réglages, ou attendez la prochaine version."
                : "La signature de la dernière version publiée est fausse : rien n'est installé. Le dépôt GitHub a "
                    + "peut-être été modifié par quelqu'un d'autre que l'auteur ; prévenez l'hôte.");
        }
        Keep(repo, manifestBytes, signature!);
        return Build(repo, manifestBytes, apiTag, apiNotes);
    }

    private static string KeptFile => Path.Combine(Engine.Root, "derniere-version.json");

    /// <summary>Le dernier manifeste reçu et sa signature, pour jouer quand GitHub ne répond pas.</summary>
    private sealed record Kept(string Repository, byte[] Manifest, string Signature);

    private static void Keep(string repo, byte[] manifest, string signature)
    {
        try
        {
            Directory.CreateDirectory(Engine.Root);
            File.WriteAllText(KeptFile, JsonSerializer.Serialize(new Kept(repo, manifest, signature)));
        }
        catch (Exception e) when (e is IOException or UnauthorizedAccessException)
        {
            // sans copie, il faudra GitHub pour jouer : comme avant
        }
    }

    /// <summary>La dernière version reçue de ce dépôt, sa signature vérifiée de nouveau ; null s'il n'y en a pas.</summary>
    public static Release? LastKnown(string repository)
    {
        try
        {
            var kept = File.Exists(KeptFile) ? JsonSerializer.Deserialize<Kept>(File.ReadAllText(KeptFile)) : null;
            return kept != null && kept.Repository == repository.Trim() && UpdateSignature.IsValid(kept.Manifest, kept.Signature)
                ? Build(kept.Repository, kept.Manifest, null, null) : null;
        }
        catch (Exception e) when (e is IOException or JsonException or UnauthorizedAccessException or InvalidOperationException)
        {
            return null;
        }
    }

    private static Release Build(string repo, byte[] manifestBytes, string? apiTag, string? apiNotes)
    {
        var manifest = JsonSerializer.Deserialize<PackManifest>(manifestBytes)
            ?? throw new InvalidOperationException("Manifeste illisible.");
        string tag = !string.IsNullOrWhiteSpace(manifest.Tag) ? manifest.Tag : apiTag ?? "v" + manifest.Version;
        string files = $"https://github.com/{repo}/releases/download/{Uri.EscapeDataString(tag)}/";
        // Les fichiers joints à la version : ceux que le manifeste nomme (« asset:nom », le launcher).
        var assets = new Dictionary<string, string>(StringComparer.Ordinal);
        foreach (var m in manifest.Mods.Concat(manifest.Extras))
        {
            if (m.Url.StartsWith("asset:", StringComparison.Ordinal))
            {
                string name = m.Url["asset:".Length..];
                assets[name] = files + Uri.EscapeDataString(name);
            }
        }
        if (manifest.Launcher != null && !string.IsNullOrWhiteSpace(manifest.Launcher.FileName))
        {
            assets[manifest.Launcher.FileName] = files + Uri.EscapeDataString(manifest.Launcher.FileName);
        }
        assets[ManifestName] = files + ManifestName;
        return new Release(tag, manifest.Notes ?? apiNotes ?? "", assets, manifest);
    }

    private static async Task<string?> TryGetStringAsync(string url, CancellationToken ct)
    {
        using var r = await Http.Client.GetAsync(url, ct);
        if (r.StatusCode == System.Net.HttpStatusCode.NotFound)
        {
            return null;
        }
        r.EnsureSuccessStatusCode();
        return await r.Content.ReadAsStringAsync(ct);
    }

    /// <summary>Adresse réelle d'un mod (résout « asset:nom »).</summary>
    public static string Resolve(Release release, PackMod mod)
    {
        if (mod.Url.StartsWith("asset:", StringComparison.Ordinal))
        {
            string name = mod.Url["asset:".Length..];
            return release.Assets.TryGetValue(name, out var u) ? u
                : throw new InvalidOperationException($"Fichier {name} absent de la version {release.Tag}.");
        }
        return mod.Url;
    }
}
