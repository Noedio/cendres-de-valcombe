using System.Diagnostics;
using System.IO;
using System.Security.Cryptography;
using System.Text.Json.Nodes;

namespace Valcombe.Launcher.Services;

/// <summary>
/// Notre propre moteur de lancement : télécharge Minecraft (jeu, bibliothèques, ressources),
/// le Java officiel de Mojang et Fabric, puis lance le jeu directement sur le serveur.
/// Tout est vérifié par empreinte et rangé dans ValcombeData/jeu.
/// </summary>
public sealed class Engine
{
    private const string VersionManifest = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private const string JavaRuntimes =
        "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

    public static string Root => Path.Combine(Paths.DataDir, "jeu");
    private static string Libraries => Path.Combine(Root, "libraries");
    private static string Assets => Path.Combine(Root, "assets");
    private static string Versions => Path.Combine(Root, "versions");
    private static string Runtimes => Path.Combine(Root, "runtime");
    public static string GameDir => Path.Combine(Root, "instance");
    public static string ModsDir => Path.Combine(GameDir, "mods");

    /// <summary>Plan de lancement : ce qu'il faut télécharger et la ligne de commande.</summary>
    public sealed class Plan
    {
        public string MinecraftVersion = "";
        public string FabricId = "";
        public string MainClass = "";
        public string AssetIndex = "";
        public string JavaComponent = "";
        public string JavaExe = "";
        public readonly List<(string Url, string Path, string? Sha1)> Files = new();
        public readonly List<string> Classpath = new();
        public JsonArray VanillaGameArgs = new();
        public JsonArray VanillaJvmArgs = new();
        public JsonArray FabricGameArgs = new();
        public JsonArray FabricJvmArgs = new();
    }

    private static async Task<JsonNode> GetJsonAsync(string url, CancellationToken ct) =>
        JsonNode.Parse(await Http.Client.GetStringAsync(url, ct))!;

    /// <summary>Les fiches du jeu déjà lues (version, Fabric, Java) : sans elles, chaque lancement les redemandait une à une.</summary>
    private static string SheetsDir => Path.Combine(Root, "fiches");

    /// <summary>
    /// Une fiche gardée sur le disque : relue tant qu'elle a moins de <paramref name="maxAge"/>, redemandée ensuite. Si
    /// le réseau manque, l'ancienne sert encore : un jeu déjà installé se lance même quand Mojang ou Fabric ne répond pas.
    /// </summary>
    private static async Task<JsonNode> SheetAsync(string name, TimeSpan maxAge, Func<Task<JsonNode>> fetch)
    {
        string file = Path.Combine(SheetsDir, name + ".json");
        JsonNode? kept = null;
        try
        {
            kept = File.Exists(file) ? JsonNode.Parse(await File.ReadAllTextAsync(file)) : null;
        }
        catch (Exception e) when (e is IOException or System.Text.Json.JsonException or UnauthorizedAccessException)
        {
            // fiche abîmée : elle est redemandée
        }
        if (kept != null && DateTime.UtcNow - File.GetLastWriteTimeUtc(file) < maxAge)
        {
            return kept;
        }
        JsonNode fresh;
        try
        {
            fresh = await fetch();
        }
        catch (Exception e) when (kept != null && e is System.Net.Http.HttpRequestException or TaskCanceledException { InnerException: TimeoutException })
        {
            return kept!;
        }
        try
        {
            Directory.CreateDirectory(SheetsDir);
            string tmp = file + ".tmp";
            await File.WriteAllTextAsync(tmp, fresh.ToJsonString());
            File.Move(tmp, file, overwrite: true);
        }
        catch (Exception e) when (e is IOException or UnauthorizedAccessException)
        {
            // la fiche n'est qu'une économie
        }
        return fresh;
    }

    /// <summary>La fiche d'une version de Minecraft : elle ne change plus une fois publiée.</summary>
    private static Task<JsonNode> VersionSheetAsync(string mcVersion, CancellationToken ct) =>
        SheetAsync("minecraft-" + mcVersion, TimeSpan.MaxValue, async () =>
        {
            var manifest = await GetJsonAsync(VersionManifest, ct);
            string url = manifest["versions"]!.AsArray()
                .FirstOrDefault(v => v!["id"]!.GetValue<string>() == mcVersion)?["url"]?.GetValue<string>()
                ?? throw new InvalidOperationException($"Version de Minecraft inconnue : {mcVersion}");
            return await GetJsonAsync(url, ct);
        });

    // ------------------------------------------------------------------
    // Règles (bibliothèques et arguments réservés à certains systèmes)
    // ------------------------------------------------------------------
    private static bool Allowed(JsonNode? rules, bool quickPlay)
    {
        if (rules is not JsonArray list)
        {
            return true;
        }
        bool allowed = false;
        foreach (var rule in list)
        {
            bool match = true;
            if (rule!["os"] is JsonObject os)
            {
                string? name = os["name"]?.GetValue<string>();
                string? arch = os["arch"]?.GetValue<string>();
                match &= name == null || name == "windows";
                match &= arch == null || arch == "x86_64" || (arch == "x86" && false);
            }
            if (rule["features"] is JsonObject features)
            {
                foreach (var (key, value) in features)
                {
                    bool have = key == "is_quick_play_multiplayer" && quickPlay;
                    match &= value!.GetValue<bool>() == have;
                }
            }
            if (match)
            {
                allowed = rule["action"]!.GetValue<string>() == "allow";
            }
        }
        return allowed;
    }

    private static string MavenPath(string coords)
    {
        string[] p = coords.Split(':');
        string classifier = p.Length > 3 ? "-" + p[3] : "";
        return $"{p[0].Replace('.', '/')}/{p[1]}/{p[2]}/{p[1]}-{p[2]}{classifier}.jar";
    }

    private static string LibraryKey(string coords)
    {
        string[] p = coords.Split(':');
        return p.Length > 3 ? $"{p[0]}:{p[1]}:{p[3]}" : $"{p[0]}:{p[1]}";
    }

    // ------------------------------------------------------------------
    // Préparation
    // ------------------------------------------------------------------
    public static async Task<Plan> PrepareAsync(string mcVersion, string loaderVersion, CancellationToken ct = default)
    {
        var plan = new Plan { MinecraftVersion = mcVersion };
        var version = await VersionSheetAsync(mcVersion, ct);

        // Jeu
        var client = version["downloads"]!["client"]!;
        string clientJar = Path.Combine(Versions, mcVersion, mcVersion + ".jar");
        plan.Files.Add((client["url"]!.GetValue<string>(), clientJar, client["sha1"]!.GetValue<string>()));

        // Fabric (ses bibliothèques passent avant celles du jeu en cas de doublon)
        var fabric = await SheetAsync($"fabric-{mcVersion}-{loaderVersion}", TimeSpan.MaxValue, () => GetJsonAsync(
            $"https://meta.fabricmc.net/v2/versions/loader/{mcVersion}/{loaderVersion}/profile/json", ct));
        plan.FabricId = fabric["id"]!.GetValue<string>();
        plan.MainClass = fabric["mainClass"]!.GetValue<string>();
        var seen = new HashSet<string>();
        foreach (var lib in fabric["libraries"]!.AsArray())
        {
            string name = lib!["name"]!.GetValue<string>();
            string rel = MavenPath(name);
            string path = Path.Combine(Libraries, rel);
            string baseUrl = lib["url"]?.GetValue<string>() ?? "https://maven.fabricmc.net/";
            plan.Files.Add((baseUrl.TrimEnd('/') + "/" + rel, path, lib["sha1"]?.GetValue<string>()));
            plan.Classpath.Add(path);
            seen.Add(LibraryKey(name));
        }
        foreach (var lib in version["libraries"]!.AsArray())
        {
            if (!Allowed(lib!["rules"], false))
            {
                continue;
            }
            string name = lib["name"]!.GetValue<string>();
            var artifact = lib["downloads"]?["artifact"];
            if (artifact == null || !seen.Add(LibraryKey(name)))
            {
                continue;
            }
            string path = Path.Combine(Libraries, artifact["path"]!.GetValue<string>());
            plan.Files.Add((artifact["url"]!.GetValue<string>(), path, artifact["sha1"]?.GetValue<string>()));
            plan.Classpath.Add(path);
        }
        plan.Classpath.Add(clientJar);

        // Ressources (sons, textures, langues)
        var assetIndex = version["assetIndex"]!;
        plan.AssetIndex = assetIndex["id"]!.GetValue<string>();
        string indexPath = Path.Combine(Assets, "indexes", plan.AssetIndex + ".json");
        if (!Valid(indexPath, assetIndex["sha1"]?.GetValue<string>()))
        {
            await Http.DownloadAsync(assetIndex["url"]!.GetValue<string>(), indexPath, null, null, ct);
        }
        var objects = JsonNode.Parse(await File.ReadAllTextAsync(indexPath, ct))!["objects"]!.AsObject();
        foreach (var (_, obj) in objects)
        {
            string hash = obj!["hash"]!.GetValue<string>();
            string sub = hash[..2] + "/" + hash;
            plan.Files.Add(("https://resources.download.minecraft.net/" + sub, Path.Combine(Assets, "objects", sub), hash));
        }

        // Java officiel de Mojang
        plan.JavaComponent = version["javaVersion"]?["component"]?.GetValue<string>() ?? "java-runtime-delta";
        var javaFiles = await JavaRuntimeFilesAsync("windows-x64", plan.JavaComponent, ct)
            ?? throw new InvalidOperationException($"Java {plan.JavaComponent} indisponible pour Windows.");
        string runtimeDir = Path.Combine(Runtimes, plan.JavaComponent);
        foreach (var (rel, f) in javaFiles)
        {
            if (f!["type"]!.GetValue<string>() == "file")
            {
                var raw = f["downloads"]!["raw"]!;
                plan.Files.Add((raw["url"]!.GetValue<string>(), Path.Combine(runtimeDir, rel), raw["sha1"]!.GetValue<string>()));
            }
        }
        plan.JavaExe = Path.Combine(runtimeDir, "bin", "javaw.exe");

        plan.VanillaGameArgs = version["arguments"]?["game"]?.AsArray() ?? new JsonArray();
        plan.VanillaJvmArgs = version["arguments"]?["jvm"]?.AsArray() ?? new JsonArray();
        plan.FabricGameArgs = fabric["arguments"]?["game"]?.AsArray() ?? new JsonArray();
        plan.FabricJvmArgs = fabric["arguments"]?["jvm"]?.AsArray() ?? new JsonArray();
        return plan;
    }

    /// <summary>
    /// Le Java officiel de Mojang pour cette version, seul (serveur local de l'hôte) : le plan ne contient
    /// que ses fichiers, à télécharger avec DownloadAsync. Il est partagé avec le jeu.
    /// </summary>
    public static async Task<Plan> PrepareJavaAsync(string mcVersion, CancellationToken ct = default)
    {
        var plan = new Plan { MinecraftVersion = mcVersion };
        plan.JavaComponent = (await JavaRequirementAsync(mcVersion, ct)).Component;
        var javaFiles = await JavaRuntimeFilesAsync("windows-x64", plan.JavaComponent, ct)
            ?? throw new InvalidOperationException($"Java {plan.JavaComponent} indisponible pour Windows.");
        string runtimeDir = Path.Combine(Runtimes, plan.JavaComponent);
        foreach (var (rel, f) in javaFiles)
        {
            if (f!["type"]!.GetValue<string>() == "file")
            {
                var raw = f["downloads"]!["raw"]!;
                plan.Files.Add((raw["url"]!.GetValue<string>(), Path.Combine(runtimeDir, rel), raw["sha1"]!.GetValue<string>()));
            }
        }
        plan.JavaExe = Path.Combine(runtimeDir, "bin", "javaw.exe");
        return plan;
    }

    /// <summary>
    /// Le Java que demande cette version de Minecraft : composant de Mojang (« java-runtime-epsilon »...) et
    /// version majeure (25...). Partagé avec l'installation sur un serveur loué (Ssh/VpsPlan).
    /// </summary>
    public static async Task<(string Component, int Major)> JavaRequirementAsync(string mcVersion, CancellationToken ct = default)
    {
        var version = await VersionSheetAsync(mcVersion, ct);
        return (version["javaVersion"]?["component"]?.GetValue<string>() ?? "java-runtime-delta",
            version["javaVersion"]?["majorVersion"]?.GetValue<int>() ?? 21);
    }

    /// <summary>
    /// Les fichiers du Java officiel de Mojang pour un système (« windows-x64 », « linux »...) : chemin relatif,
    /// puis l'entrée du manifeste (type « file », « directory » ou « link »). Null si Mojang ne le publie pas.
    /// </summary>
    public static async Task<JsonObject?> JavaRuntimeFilesAsync(string platform, string component, CancellationToken ct = default)
    {
        // Mojang corrige Java de temps en temps : la fiche est redemandée chaque semaine.
        var sheet = await SheetAsync($"java-{platform}-{component}", TimeSpan.FromDays(7), async () =>
        {
            var runtimes = await GetJsonAsync(JavaRuntimes, ct);
            var entry = runtimes[platform]?[component]?.AsArray().FirstOrDefault();
            return entry == null ? new JsonObject() : await GetJsonAsync(entry["manifest"]!["url"]!.GetValue<string>(), ct);
        });
        return sheet["files"]?.AsObject();
    }

    // ------------------------------------------------------------------
    // Téléchargement (en parallèle, empreintes vérifiées)
    // ------------------------------------------------------------------
    /// <summary>Empreinte déjà vérifiée d'un fichier, tant que sa taille et sa date n'ont pas changé.</summary>
    private sealed record Checked(long Size, long Written, string Sha1);

    /// <summary>
    /// Relevé des empreintes vérifiées (« valcombe-empreintes.json » dans l'instance) : à chaque JOUER, des milliers de
    /// fichiers étaient relus en entier pour recalculer leur empreinte ; seul un fichier dont la taille ou la date a
    /// changé l'est désormais.
    /// </summary>
    private static readonly object CheckedLock = new();
    private static Dictionary<string, Checked>? _checked;
    private static bool _checkedDirty;
    private static string CheckedFile => Path.Combine(Root, "valcombe-empreintes.json");

    private static Dictionary<string, Checked> CheckedFiles()
    {
        if (_checked != null)
        {
            return _checked;
        }
        try
        {
            _checked = File.Exists(CheckedFile)
                ? System.Text.Json.JsonSerializer.Deserialize<Dictionary<string, Checked>>(File.ReadAllText(CheckedFile)) ?? new()
                : new();
        }
        catch (Exception e) when (e is IOException or System.Text.Json.JsonException or UnauthorizedAccessException)
        {
            _checked = new(); // relevé illisible : tout sera revérifié une fois
        }
        return _checked;
    }

    public static void SaveChecked()
    {
        lock (CheckedLock)
        {
            if (!_checkedDirty || _checked == null)
            {
                return;
            }
            try
            {
                Directory.CreateDirectory(Root);
                string tmp = CheckedFile + ".tmp";
                File.WriteAllText(tmp, System.Text.Json.JsonSerializer.Serialize(_checked));
                File.Move(tmp, CheckedFile, overwrite: true);
                _checkedDirty = false;
            }
            catch (Exception e) when (e is IOException or UnauthorizedAccessException)
            {
                // le relevé est une économie, pas une garantie : la prochaine fois, les empreintes seront recalculées
            }
        }
    }

    /// <summary>Oublie les empreintes et les fiches gardées : tout sera relu et vérifié (« Réparer »).</summary>
    public static void ForgetChecks()
    {
        lock (CheckedLock)
        {
            _checked = new();
            _checkedDirty = false;
            File.Delete(CheckedFile);
        }
        if (Directory.Exists(SheetsDir))
        {
            Directory.Delete(SheetsDir, true);
        }
    }

    /// <summary>Un mod ou un pack déjà là, avec la bonne empreinte SHA-512 (relu seulement s'il a changé depuis).</summary>
    public static bool ValidSha512(string path, string sha512) => Http.IsSha512(sha512) && Valid(path, sha512);

    /// <summary>Le fichier est-il là, avec cette empreinte ? SHA-1 (Mojang) ou SHA-512 (nos mods), selon sa longueur.</summary>
    private static bool Valid(string path, string? sha1)
    {
        var info = new FileInfo(path);
        if (!info.Exists)
        {
            return false;
        }
        if (sha1 == null)
        {
            return true;
        }
        long written = info.LastWriteTimeUtc.Ticks;
        lock (CheckedLock)
        {
            if (CheckedFiles().TryGetValue(path, out var c) && c.Size == info.Length && c.Written == written
                && c.Sha1.Equals(sha1, StringComparison.OrdinalIgnoreCase))
            {
                return true;
            }
        }
        string actual;
        using (var s = File.OpenRead(path))
        {
            actual = Convert.ToHexString(sha1.Length == 128 ? SHA512.HashData(s) : SHA1.HashData(s));
        }
        bool ok = actual.Equals(sha1, StringComparison.OrdinalIgnoreCase);
        lock (CheckedLock)
        {
            if (ok)
            {
                CheckedFiles()[path] = new Checked(info.Length, written, actual);
            }
            else
            {
                CheckedFiles().Remove(path);
            }
            _checkedDirty = true;
        }
        return ok;
    }

    public static async Task DownloadAsync(Plan plan, IProgress<(string, double)> progress, CancellationToken ct = default)
    {
        // Hors du fil de l'interface, et sur plusieurs cœurs : la fenêtre ne se fige plus pendant la vérification.
        var todo = await Task.Run(() => plan.Files.AsParallel().WithDegreeOfParallelism(4).WithCancellation(ct)
            .Where(f => !Valid(f.Path, f.Sha1)).ToList(), ct);
        SaveChecked();
        int done = 0;
        await Parallel.ForEachAsync(todo, new ParallelOptions { MaxDegreeOfParallelism = 12, CancellationToken = ct },
            async (f, token) =>
            {
                // Des milliers de petits fichiers : une coupure sur l'un d'eux ne doit pas tout arrêter.
                for (int attempt = 1; ; attempt++)
                {
                    try
                    {
                        await Http.DownloadAsync(f.Url, f.Path, null, null, token);
                        if (Valid(f.Path, f.Sha1))
                        {
                            break;
                        }
                        File.Delete(f.Path);
                        throw new InvalidDataException("Fichier corrompu : " + Path.GetFileName(f.Path));
                    }
                    catch (Exception e) when (attempt < 3 && !token.IsCancellationRequested
                        && e is System.Net.Http.HttpRequestException or IOException or InvalidDataException or TaskCanceledException)
                    {
                        await Task.Delay(TimeSpan.FromSeconds(attempt), token);
                    }
                }
                int n = Interlocked.Increment(ref done);
                if (n % 25 == 0 || n == todo.Count)
                {
                    string speed = Http.SpeedText();
                    progress.Report(($"Téléchargement du jeu : {n} / {todo.Count} fichiers" + (speed.Length > 0 ? $" ({speed})" : ""),
                        (double)n / todo.Count));
                }
            });
        if (todo.Count > 0)
            SaveChecked(); // les fichiers tout juste téléchargés ne sont pas relus au prochain lancement
    }

    // ------------------------------------------------------------------
    // Lancement
    // ------------------------------------------------------------------
    /// <summary>Construit la ligne de commande (le jeton n'est jamais écrit sur le disque).</summary>
    public static List<string> BuildArguments(Plan plan, MinecraftAccount account, string clientId, int maxMemoryMb, string server)
    {
        bool quickPlay = !string.IsNullOrWhiteSpace(server);
        var vars = new Dictionary<string, string>
        {
            ["auth_player_name"] = account.Name,
            ["version_name"] = plan.FabricId,
            ["game_directory"] = GameDir,
            ["assets_root"] = Assets,
            ["assets_index_name"] = plan.AssetIndex,
            ["auth_uuid"] = account.Uuid,
            ["auth_access_token"] = account.AccessToken,
            ["clientid"] = clientId,
            ["auth_xuid"] = account.Xuid,
            ["user_type"] = "msa",
            ["version_type"] = "release",
            ["natives_directory"] = Path.Combine(Versions, plan.MinecraftVersion, "natives"),
            ["launcher_name"] = "valcombe",
            ["launcher_version"] = "0.2",
            ["classpath"] = string.Join(";", plan.Classpath),
            ["classpath_separator"] = ";",
            ["library_directory"] = Libraries,
            ["quickPlayMultiplayer"] = server.Trim(),
        };
        string Fill(string s)
        {
            foreach (var (k, v) in vars)
            {
                s = s.Replace("${" + k + "}", v);
            }
            return s;
        }
        IEnumerable<string> Expand(JsonArray args)
        {
            foreach (var a in args)
            {
                if (a is JsonValue v)
                {
                    yield return Fill(v.GetValue<string>());
                }
                else if (a is JsonObject o && Allowed(o["rules"], quickPlay))
                {
                    if (o["value"] is JsonArray many)
                    {
                        foreach (var x in many)
                        {
                            yield return Fill(x!.GetValue<string>());
                        }
                    }
                    else
                    {
                        yield return Fill(o["value"]!.GetValue<string>());
                    }
                }
            }
        }
        // Plantage de Java ou du pilote graphique : le fichier d'erreur va dans logs/ (repris par le rapport).
        var result = new List<string> { $"-Xmx{maxMemoryMb}m", "-Xms1024m",
            "-XX:ErrorFile=" + Path.Combine(GameDir, "logs", "hs_err_pid%p.log"), "-XX:+ExitOnOutOfMemoryError" };
        result.AddRange(Expand(plan.VanillaJvmArgs));
        result.AddRange(Expand(plan.FabricJvmArgs));
        result.Add(plan.MainClass);
        var game = Expand(plan.VanillaGameArgs).Concat(Expand(plan.FabricGameArgs)).ToList();
        // On retire les paires dont la valeur n'a pas pu être remplie (option inconnue de ce launcher).
        for (int i = 0; i < game.Count; i++)
        {
            bool unresolved = game[i].Contains("${");
            if (unresolved)
            {
                if (i > 0 && game[i - 1].StartsWith("--"))
                {
                    game.RemoveAt(i - 1);
                    i--;
                }
                game.RemoveAt(i);
                i--;
            }
        }
        result.AddRange(game);
        return result;
    }

    public static Process Launch(Plan plan, List<string> args)
    {
        Directory.CreateDirectory(GameDir);
        var psi = new ProcessStartInfo(plan.JavaExe)
        {
            WorkingDirectory = GameDir,
            UseShellExecute = false,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            CreateNoWindow = true,
        };
        foreach (string a in args)
        {
            psi.ArgumentList.Add(a);
        }
        var game = Process.Start(psi) ?? throw new InvalidOperationException("Java n'a pas démarré.");
        // Toute la sortie du jeu, écrite au fil de l'eau : elle reste lisible même après un arrêt brutal
        // (le journal du jeu, lui, est écrit par paquets et perd ses dernières lignes).
        Directory.CreateDirectory(Path.Combine(GameDir, "logs"));
        var output = new StreamWriter(Path.Combine(GameDir, "logs", "sortie-jeu.log"), false) { AutoFlush = true };
        var gate = new object();
        void Write(string? line)
        {
            if (line == null)
            {
                return;
            }
            lock (gate)
            {
                try
                {
                    output.WriteLine(line);
                }
                catch (ObjectDisposedException)
                {
                }
            }
        }
        game.OutputDataReceived += (_, e) => Write(e.Data);
        game.ErrorDataReceived += (_, e) => Write(e.Data);
        game.EnableRaisingEvents = true;
        game.Exited += (_, _) =>
        {
            Thread.Sleep(500);
            lock (gate)
            {
                try
                {
                    output.WriteLine($"[launcher] Le jeu s'est arrêté (code {game.ExitCode}).");
                }
                catch (Exception)
                {
                }
                output.Dispose();
            }
        };
        game.BeginOutputReadLine();
        game.BeginErrorReadLine();
        return game;
    }
}
