using System.IO;
using System.Net.Http;
using System.Net.Http.Json;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;

namespace Valcombe.Launcher.Services;

/// <summary>Compte Minecraft prêt à lancer le jeu.</summary>
/// <param name="Expires">Fin de validité du jeton (un jour environ).</param>
/// <param name="Skin">Adresse de son apparence chez Mojang ; vide si elle est inconnue.</param>
public sealed record MinecraftAccount(string Name, string Uuid, string AccessToken, string Xuid, DateTime Expires = default, string Skin = "");

/// <summary>
/// Connexion Microsoft intégrée (nécessite un ID d'application Azure validé par Microsoft) :
/// dans le navigateur (le joueur n'a rien à recopier) ou, en secours, par un code à saisir sur microsoft.com/link ;
/// puis Xbox Live, XSTS et services Minecraft. Le jeton de renouvellement et la session de jeu du jour sont gardés
/// chiffrés (DPAPI Windows) : on ne se reconnecte pas, et un lancement ne refait pas toute la chaîne.
/// </summary>
public sealed class MicrosoftAuth
{
    private const string Scope = "XboxLive.signin offline_access";
    private const string Authority = "https://login.microsoftonline.com/consumers/oauth2/v2.0";
    private readonly string _clientId;

    public MicrosoftAuth(string clientId)
    {
        _clientId = clientId.Trim();
    }

    private static string TokenFile => Path.Combine(Paths.DataDir, "compte.bin");

    /// <summary>La session de jeu du jour (jeton Minecraft, pseudo).</summary>
    private static string SessionFile => Path.Combine(Paths.DataDir, "session.bin");

    public static bool HasSavedAccount => File.Exists(TokenFile);

    public static void SignOut()
    {
        foreach (string file in new[] { TokenFile, SessionFile })
        {
            if (File.Exists(file))
            {
                File.Delete(file);
            }
        }
    }

    private static MinecraftAccount? SavedSession()
    {
        try
        {
            return File.Exists(SessionFile)
                ? JsonSerializer.Deserialize<MinecraftAccount>(Dpapi.Unprotect(File.ReadAllBytes(SessionFile))) : null;
        }
        catch (Exception)
        {
            return null; // illisible (autre compte Windows, fichier abîmé) : la chaîne complète la remplacera
        }
    }

    /// <summary>Code à afficher au joueur pendant la connexion.</summary>
    public sealed record DeviceCode(string UserCode, string VerificationUri, string Message);

    // ------------------------------------------------------------------
    // Connexion par code
    // ------------------------------------------------------------------
    public async Task<MinecraftAccount> SignInAsync(Action<DeviceCode> showCode, CancellationToken ct)
    {
        var start = await PostFormAsync($"{Authority}/devicecode", new() { ["client_id"] = _clientId, ["scope"] = Scope }, ct);
        string deviceCode = start["device_code"]!.GetValue<string>();
        int interval = start["interval"]?.GetValue<int>() ?? 5;
        showCode(new DeviceCode(start["user_code"]!.GetValue<string>(), start["verification_uri"]!.GetValue<string>(),
            start["message"]?.GetValue<string>() ?? ""));
        while (true)
        {
            await Task.Delay(TimeSpan.FromSeconds(interval), ct);
            var resp = await Http.Client.PostAsync($"{Authority}/token", new FormUrlEncodedContent(new Dictionary<string, string>
            {
                ["grant_type"] = "urn:ietf:params:oauth:grant-type:device_code",
                ["client_id"] = _clientId,
                ["device_code"] = deviceCode,
            }), ct);
            var json = JsonNode.Parse(await resp.Content.ReadAsStringAsync(ct))!;
            if (resp.IsSuccessStatusCode)
            {
                return await FinishAsync(json, ct);
            }
            string error = json["error"]?.GetValue<string>() ?? "";
            if (error == "authorization_pending")
            {
                continue;
            }
            if (error == "slow_down")
            {
                interval += 5;
                continue;
            }
            throw new InvalidOperationException(error == "expired_token" ? "Le code a expiré, recommencez." : "Connexion refusée : " + error);
        }
    }

    // ------------------------------------------------------------------
    // Connexion dans le navigateur
    // ------------------------------------------------------------------
    /// <summary>L'application n'accepte pas le retour vers ce PC : il faut passer par le code.</summary>
    public sealed class BrowserRefusedException : Exception
    {
    }

    /// <summary>
    /// Ouvre la page de Microsoft dans le navigateur, qui revient tout seul au launcher : aucun code à recopier. Le
    /// retour passe par une adresse de ce PC (http://localhost, port libre), avec une preuve (PKCE) et un numéro
    /// tiré au sort que seule cette demande connaît.
    /// </summary>
    public async Task<MinecraftAccount> SignInWithBrowserAsync(Action<string> open, CancellationToken ct)
    {
        string verifier = RandomText();
        string state = RandomText();
        using var back = new BrowserReturn();
        string redirect = $"http://localhost:{back.Port}";
        string url = $"{Authority}/authorize?" + string.Join("&", new Dictionary<string, string>
        {
            ["client_id"] = _clientId,
            ["response_type"] = "code",
            ["redirect_uri"] = redirect,
            ["scope"] = Scope,
            ["state"] = state,
            ["code_challenge"] = Base64Url(SHA256.HashData(Encoding.ASCII.GetBytes(verifier))),
            ["code_challenge_method"] = "S256",
            ["prompt"] = "select_account",
        }.Select(p => p.Key + "=" + Uri.EscapeDataString(p.Value)));
        if (await RedirectRefusedAsync(url, ct))
        {
            throw new BrowserRefusedException();
        }
        open(url);
        string code = await back.WaitAsync(state, ct);
        using var resp = await Http.Client.PostAsync($"{Authority}/token", new FormUrlEncodedContent(new Dictionary<string, string>
        {
            ["grant_type"] = "authorization_code",
            ["client_id"] = _clientId,
            ["code"] = code,
            ["redirect_uri"] = redirect,
            ["code_verifier"] = verifier,
            ["scope"] = Scope,
        }), ct);
        string body = await resp.Content.ReadAsStringAsync(ct);
        if (!resp.IsSuccessStatusCode)
        {
            throw new InvalidOperationException("Microsoft n'a pas validé la connexion : recommencez.");
        }
        return await FinishAsync(JsonNode.Parse(body)!, ct);
    }

    /// <summary>
    /// Microsoft refuse-t-il l'adresse de retour (elle doit être déclarée sur la fiche Azure de l'application) ? On le
    /// demande avant d'ouvrir le navigateur : sinon le joueur tomberait sur une page d'erreur sans issue.
    /// </summary>
    private static async Task<bool> RedirectRefusedAsync(string url, CancellationToken ct)
    {
        try
        {
            using var limit = CancellationTokenSource.CreateLinkedTokenSource(ct);
            limit.CancelAfter(TimeSpan.FromSeconds(8));
            using var resp = await Http.Client.GetAsync(url, limit.Token);
            string said = Uri.UnescapeDataString(resp.RequestMessage?.RequestUri?.ToString() ?? "")
                + await resp.Content.ReadAsStringAsync(limit.Token);
            return SaysRedirectRefused(said);
        }
        catch (Exception) when (!ct.IsCancellationRequested)
        {
            return false; // sans réponse claire, le navigateur dira ce qu'il en est ; le code reste proposé à côté
        }
    }

    /// <summary>Les refus connus : « invalid_request » de login.live.com, AADSTS50011 et AADSTS900971 d'Entra.</summary>
    public static bool SaysRedirectRefused(string text) =>
        System.Text.RegularExpressions.Regex.IsMatch(text,
            @"AADSTS(50011|900971|500113)|error=invalid_request|input[ +]parameter[ +]['""&#;0-9a-z]*redirect_uri",
            System.Text.RegularExpressions.RegexOptions.IgnoreCase);

    private static string RandomText() => Base64Url(RandomNumberGenerator.GetBytes(32));

    private static string Base64Url(byte[] b) => Convert.ToBase64String(b).TrimEnd('=').Replace('+', '-').Replace('/', '_');

    // ------------------------------------------------------------------
    // Reconnexion
    // ------------------------------------------------------------------
    /// <summary>
    /// Reconnexion silencieuse (null s'il n'y a pas de compte ou si Microsoft demande de se reconnecter). La session du
    /// jour sert d'abord : une seule question à Minecraft au lieu de cinq. Une panne passagère ne déconnecte pas.
    /// </summary>
    public async Task<MinecraftAccount?> RefreshAsync(CancellationToken ct)
    {
        if (!HasSavedAccount)
        {
            return null;
        }
        var session = SavedSession();
        if (session != null && session.Expires > DateTime.UtcNow.AddHours(1)
            && await ProfileAsync(session.AccessToken, ct) is (_, { } known))
        {
            return session with { Name = known["name"]!.GetValue<string>() };
        }
        string refresh;
        try
        {
            refresh = Encoding.UTF8.GetString(Dpapi.Unprotect(await File.ReadAllBytesAsync(TokenFile, ct)));
        }
        catch (Exception e) when (e is not (IOException or UnauthorizedAccessException or OperationCanceledException))
        {
            SignOut(); // dossier venu d'un autre PC ou d'un autre compte Windows : ce compte ne se lit pas ici
            return null;
        }
        using var resp = await Http.Client.PostAsync($"{Authority}/token", new FormUrlEncodedContent(new Dictionary<string, string>
        {
            ["grant_type"] = "refresh_token",
            ["client_id"] = _clientId,
            ["refresh_token"] = refresh,
            ["scope"] = Scope,
        }), ct);
        string body = await resp.Content.ReadAsStringAsync(ct);
        if (!resp.IsSuccessStatusCode)
        {
            if (body.Contains("invalid_grant") || body.Contains("interaction_required"))
            {
                SignOut();
                return null;
            }
            throw new InvalidOperationException($"Microsoft ne répond pas correctement (code {(int)resp.StatusCode}) : réessayez dans un moment.");
        }
        return await FinishAsync(JsonNode.Parse(body)!, ct);
    }

    // ------------------------------------------------------------------
    // Chaîne Xbox → Minecraft
    // ------------------------------------------------------------------
    private async Task<MinecraftAccount> FinishAsync(JsonNode msToken, CancellationToken ct)
    {
        string accessToken = msToken["access_token"]!.GetValue<string>();
        string? refresh = msToken["refresh_token"]?.GetValue<string>();
        if (refresh != null)
        {
            Directory.CreateDirectory(Paths.DataDir);
            await File.WriteAllBytesAsync(TokenFile, Dpapi.Protect(Encoding.UTF8.GetBytes(refresh)), ct);
        }

        var xbl = await PostJsonAsync("https://user.auth.xboxlive.com/user/authenticate", new JsonObject
        {
            ["Properties"] = new JsonObject
            {
                ["AuthMethod"] = "RPS",
                ["SiteName"] = "user.auth.xboxlive.com",
                ["RpsTicket"] = "d=" + accessToken,
            },
            ["RelyingParty"] = "http://auth.xboxlive.com",
            ["TokenType"] = "JWT",
        }, ct);
        string xblToken = xbl["Token"]!.GetValue<string>();

        var xsts = await PostJsonAsync("https://xsts.auth.xboxlive.com/xsts/authorize", new JsonObject
        {
            ["Properties"] = new JsonObject { ["SandboxId"] = "RETAIL", ["UserTokens"] = new JsonArray(xblToken) },
            ["RelyingParty"] = "rp://api.minecraftservices.com/",
            ["TokenType"] = "JWT",
        }, ct, xstsErrors: true);
        string xstsToken = xsts["Token"]!.GetValue<string>();
        string uhs = xsts["DisplayClaims"]!["xui"]![0]!["uhs"]!.GetValue<string>();

        var mc = await PostJsonAsync("https://api.minecraftservices.com/authentication/login_with_xbox",
            new JsonObject { ["identityToken"] = $"XBL3.0 x={uhs};{xstsToken}" }, ct);
        string mcToken = mc["access_token"]!.GetValue<string>();
        var expires = DateTime.UtcNow.AddSeconds(mc["expires_in"]?.GetValue<int>() ?? 0);

        var (status, profile) = await ProfileAsync(mcToken, ct);
        if (profile == null)
        {
            throw new InvalidOperationException(status == System.Net.HttpStatusCode.NotFound
                ? "Ce compte Microsoft ne possède pas Minecraft Java Edition (ou n'a pas encore choisi son pseudo sur minecraft.net)."
                : $"Les services de Minecraft ne répondent pas correctement (code {(int)status}) : réessayez dans un moment.");
        }
        var account = new MinecraftAccount(profile["name"]!.GetValue<string>(), profile["id"]!.GetValue<string>(), mcToken, "0", expires, SkinOf(profile));
        try
        {
            await File.WriteAllBytesAsync(SessionFile, Dpapi.Protect(JsonSerializer.SerializeToUtf8Bytes(account)), ct);
        }
        catch (Exception e) when (e is IOException or UnauthorizedAccessException)
        {
            // la session du jour n'est qu'une économie
        }
        return account;
    }

    /// <summary>L'apparence portée, chez Mojang seulement (l'adresse est annoncée en http).</summary>
    private static string SkinOf(JsonNode profile)
    {
        string? url = (profile["skins"] as JsonArray)?.FirstOrDefault(s => (string?)s?["state"] == "ACTIVE")?["url"]?.GetValue<string>();
        return Uri.TryCreate(url, UriKind.Absolute, out var u) && u.Host == "textures.minecraft.net" ? $"https://{u.Host}{u.AbsolutePath}" : "";
    }

    private static async Task<(System.Net.HttpStatusCode Status, JsonNode? Profile)> ProfileAsync(string mcToken, CancellationToken ct)
    {
        using var req = new HttpRequestMessage(HttpMethod.Get, "https://api.minecraftservices.com/minecraft/profile");
        req.Headers.Authorization = new("Bearer", mcToken);
        using var resp = await Http.Client.SendAsync(req, ct);
        return (resp.StatusCode, resp.IsSuccessStatusCode ? JsonNode.Parse(await resp.Content.ReadAsStringAsync(ct)) : null);
    }

    private static async Task<JsonNode> PostFormAsync(string url, Dictionary<string, string> form, CancellationToken ct)
    {
        var resp = await Http.Client.PostAsync(url, new FormUrlEncodedContent(form), ct);
        string body = await resp.Content.ReadAsStringAsync(ct);
        if (!resp.IsSuccessStatusCode)
        {
            throw new InvalidOperationException("Microsoft a refusé la demande. L'ID d'application est-il correct et validé ?");
        }
        return JsonNode.Parse(body)!;
    }

    private static async Task<JsonNode> PostJsonAsync(string url, JsonObject body, CancellationToken ct, bool xstsErrors = false)
    {
        var req = new HttpRequestMessage(HttpMethod.Post, url) { Content = JsonContent.Create(body) };
        req.Headers.Accept.ParseAdd("application/json");
        var resp = await Http.Client.SendAsync(req, ct);
        string text = await resp.Content.ReadAsStringAsync(ct);
        if (!resp.IsSuccessStatusCode)
        {
            if (xstsErrors && text.Contains("2148916233"))
            {
                throw new InvalidOperationException("Ce compte Microsoft n'a pas de profil Xbox : créez-le sur xbox.com, puis réessayez.");
            }
            if (xstsErrors && text.Contains("2148916238"))
            {
                throw new InvalidOperationException("Compte enfant : il doit être ajouté à une famille Microsoft par un adulte.");
            }
            throw new InvalidOperationException($"Connexion impossible ({(int)resp.StatusCode}) sur {new Uri(url).Host}.");
        }
        return JsonNode.Parse(text)!;
    }

    // Le chiffrement local (DPAPI, lié à la session Windows) est dans Dpapi.cs : il sert aussi aux clés
    // d'administration des serveurs distants.
}
