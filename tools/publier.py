"""Publie une version des Cendres de Valcombe en une commande.

Seul texte à écrire avant : NOTES-<version>.md à la racine du dépôt (titre « # Valcombe x.y.z : ... », puis un
premier paragraphe qui devient la nouvelle du launcher). Ensuite, depuis la racine du dépôt :

    python tools/publier.py 0.15.0            prépare tout, montre le résumé, publie après confirmation
    python tools/publier.py 0.15.0 --essai    prépare tout et montre ce qui serait publié, sans rien publier
    python tools/publier.py 0.15.0 --tests    relance aussi les tests JUnit (sinon : build sans les tests)

Ce que fait le script, dans l'ordre :
  1. numéros : version= de minecraft/gradle.properties ; <Version> du launcher seulement si launcher/ a changé
     depuis la version précédente (le launcher des joueurs ne se met à jour que s'il a changé) ;
  2. nouvelle en tête de minecraft/news.json, tirée du titre et du premier paragraphe des notes ;
  3. dotnet publish du launcher (s'il a changé), ./gradlew build, make_modpack.py (adresse du serveur officiel :
     server_address de gradle.properties), signature du manifeste (tools/signer, clé privée hors du dépôt) ;
  4. résumé, puis, après « oui » : commit, fusion dans main, étiquette vX.Y.Z, push ;
  5. version GitHub (gh release create) avec ses fichiers et les notes, puis ménage des anciens fichiers de dist/.

Sans CI : tout se passe sur ce PC, en une à deux minutes (plus les tests s'ils sont demandés).
"""
import datetime
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MC = ROOT / "minecraft"
LAUNCHER = ROOT / "launcher"
DIST = MC / "dist"
PROPS = MC / "gradle.properties"
CSPROJ = LAUNCHER / "ValcombeLauncher.csproj"
NEWS = MC / "news.json"
EXE = LAUNCHER / "publish" / "ValcombeLauncher.exe"
MAIN = "main"
MOIS = ["janv.", "févr.", "mars", "avr.", "mai", "juin", "juil.", "août", "sept.", "oct.", "nov.", "déc."]


def stop(message):
    raise SystemExit("Publication arrêtée : " + message)


def run(cmd, cwd=ROOT, capture=False, check=True):
    """Lance une commande ; affiche sa sortie, sauf capture (rendue en texte)."""
    shown = " ".join(str(c) for c in cmd)
    if not capture:
        print(f"  > {shown}")
    try:
        r = subprocess.run([str(c) for c in cmd], cwd=cwd, text=True, encoding="utf-8", errors="replace",
                           capture_output=capture, shell=False)
    except OSError as e:
        stop(f"« {cmd[0]} » introuvable ou impossible à lancer ({e}). Est-il installé et dans le PATH ?")
    if check and r.returncode != 0:
        detail = (r.stderr or r.stdout or "").strip()[-1500:] if capture else ""
        stop(f"« {shown} » a échoué (code {r.returncode}). {detail}")
    # rstrip seulement : l'espace de tête compte dans « git status --porcelain » (« M chemin »).
    return (r.stdout or "").rstrip() if capture else r.returncode


def git(*args, check=True):
    return run(["git", *args], capture=True, check=check)


def props():
    out = {}
    for line in PROPS.read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.strip().startswith("#"):
            k, v = line.split("=", 1)
            out[k.strip()] = v.strip()
    return out


def replace_in(path, pattern, value, what):
    """Remplace la première occurrence de pattern (un groupe « avant », un groupe « après ») sans toucher aux fins
    de ligne du fichier."""
    data = path.read_bytes().decode("utf-8")
    new, n = re.subn(pattern, lambda m: m.group(1) + value + m.group(2), data, count=1)
    if n != 1:
        stop(f"{what} introuvable dans {path.name}.")
    path.write_bytes(new.encode("utf-8"))


def version_key(tag):
    return tuple(int(x) for x in re.findall(r"\d+", tag))


def previous_tag(version):
    tags = [t for t in git("tag", "--list", "v*").splitlines() if re.fullmatch(r"v\d+\.\d+\.\d+", t)]
    older = sorted((t for t in tags if version_key(t) < version_key(version)), key=version_key)
    return older[-1] if older else None


def notes_parts(notes, version):
    """Titre (sans « Valcombe x.y.z : ») et premier paragraphe des notes."""
    lines = notes.splitlines()
    title = ""
    for line in lines:
        if line.startswith("# "):
            title = re.sub(r"^#\s*(Valcombe\s+)?" + re.escape(version) + r"\s*:\s*", "", line).strip()
            break
    paragraph = []
    started = False
    for line in lines:
        if line.startswith("#"):
            if started:
                break
            continue
        if line.strip():
            started = True
            paragraph.append(line.strip())
        elif started:
            break
    text = re.sub(r"\*\*|`", "", " ".join(paragraph))
    return title, text


def update_news(version, title, text):
    news = json.loads(NEWS.read_text(encoding="utf-8"))
    today = datetime.date.today()
    entry = {
        "date": f"{today.day} {MOIS[today.month - 1]} {today.year}",
        "title": f"Version {version}" + (f" : {title}" if title else ""),
        "text": text,
    }
    # Une nouvelle déjà écrite pour cette version est remplacée (relance du script, ou nouvelle écrite à la main).
    news = [n for n in news if not n.get("title", "").startswith(f"Version {version} ")
            and n.get("title") != f"Version {version}"]
    news.insert(0, entry)
    NEWS.write_text(json.dumps(news, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return entry


def gradle():
    return MC / ("gradlew.bat" if sys.platform == "win32" else "gradlew")


def main():
    args = sys.argv[1:]
    trial = "--essai" in args
    tests = "--tests" in args
    versions = [a for a in args if not a.startswith("--")]
    if len(versions) != 1 or not re.fullmatch(r"\d+\.\d+\.\d+", versions[0]):
        stop("donnez le numéro de la version, par exemple : python tools/publier.py 0.15.0 [--essai] [--tests]")
    version = versions[0]
    tag = f"v{version}"
    p = props()
    repo = p.get("github_repository", "")
    if not repo:
        stop("github_repository manque dans minecraft/gradle.properties.")

    print(f"Version {version}{' (essai : rien ne sera publié)' if trial else ''}")
    notes_file = ROOT / f"NOTES-{version}.md"
    if not notes_file.exists():
        stop(f"écrivez d'abord {notes_file.name} à la racine du dépôt (c'est le seul texte à écrire).")
    # Les étiquettes du dépôt GitHub d'abord : une version publiée depuis un autre PC compte aussi.
    git("fetch", "--tags", "--quiet", "origin", check=False)
    if git("tag", "--list", tag):
        stop(f"l'étiquette {tag} existe déjà : cette version est publiée.")
    if not trial and subprocess.run(["gh", "auth", "status"], cwd=ROOT, capture_output=True).returncode != 0:
        stop("gh (GitHub CLI) n'est pas connecté à GitHub : gh auth login.")
    branch = git("rev-parse", "--abbrev-ref", "HEAD")
    if branch == "HEAD":
        stop("le dépôt n'est sur aucune branche.")
    # Le script ne commite que ses propres fichiers (et les notes) : le reste doit déjà l'être.
    own = {"minecraft/gradle.properties", "minecraft/news.json", "launcher/ValcombeLauncher.csproj", notes_file.name}
    pending = [line[3:] for line in git("status", "--porcelain", "--untracked-files=no").splitlines()
               if line[3:] not in own]
    if pending:
        stop("des changements ne sont pas commités : " + ", ".join(pending[:8]) + ". Commitez-les d'abord.")

    # 1. Numéros -------------------------------------------------------------------------------------------
    prev = previous_tag(version)
    launcher_changed = True
    if prev:
        # Les .md du launcher (sa documentation) ne comptent pas : ils ne justifient pas 60 Mo à retélécharger.
        launcher_changed = subprocess.run(["git", "diff", "--quiet", prev, "HEAD", "--", "launcher/",
                                           ":(exclude)launcher/*.md"], cwd=ROOT).returncode != 0
    replace_in(PROPS, r"(\nversion=)[^\r\n]*(\r?\n)", version, "version=")
    if launcher_changed:
        replace_in(CSPROJ, r"(<Version>)[^<]*(</Version>)", version, "<Version>")
    csproj_version = re.search(r"<Version>([^<]*)</Version>", CSPROJ.read_text(encoding="utf-8")).group(1)
    print(f"  version précédente : {prev or '(aucune)'} ; launcher "
          + (f"changé : il passe en {version}" if launcher_changed else f"inchangé ({csproj_version})"))

    # 2. Nouvelle --------------------------------------------------------------------------------------------
    title, text = notes_parts(notes_file.read_text(encoding="utf-8"), version)
    if not text:
        stop(f"{notes_file.name} n'a pas de premier paragraphe (il devient la nouvelle du launcher).")
    entry = update_news(version, title, text)
    print(f"  nouvelle : {entry['title']}")

    # 3. Fabrication ------------------------------------------------------------------------------------------
    if launcher_changed:
        run(["dotnet", "publish", "-c", "Release", "-o", "publish", "-nologo", "-v", "q"], cwd=LAUNCHER)
    elif not EXE.exists():
        run(["dotnet", "publish", "-c", "Release", "-o", "publish", "-nologo", "-v", "q"], cwd=LAUNCHER)
    run([gradle(), "build", "--quiet"] + ([] if tests else ["-x", "test"]), cwd=MC)
    run([sys.executable, "tools/make_modpack.py"], cwd=MC)
    manifest = DIST / "valcombe-pack.json"
    run(["dotnet", "run", "--project", "tools/signer", "--", "signer", manifest])
    run(["dotnet", "run", "--project", "tools/signer", "--", "verifier", manifest])
    # La clé qui signe doit être celle que les launchers installés connaissent, sinon ils refuseront tous la version.
    signing_key = run(["dotnet", "run", "--project", "tools/signer", "--", "publique"], capture=True).splitlines()[-1].strip()
    known = re.search(r'PublicKey\s*=\s*"([^"]+)"', (LAUNCHER / "Services" / "UpdateSignature.cs").read_text(encoding="utf-8"))
    if not known or known.group(1) != signing_key:
        stop("la clé de publication de ce PC n'est pas celle que connaissent les launchers (Services/UpdateSignature.cs). "
             "Reprenez la copie de sauvegarde de la clé privée : avec une autre clé, aucun launcher n'accepterait "
             "la mise à jour.")
    files = [
        manifest,
        DIST / "valcombe-pack.json.sig",
        DIST / f"valcombe-{version}.jar",
        DIST / f"Valcombe-{version}.mrpack",
        DIST / "Valcombe.mrpack",
        EXE,
    ]
    missing = [f.name for f in files if not f.exists()]
    if missing:
        stop("fichiers manquants : " + ", ".join(missing))
    pack = json.loads(manifest.read_text(encoding="utf-8"))

    # 4. Résumé et confirmation ----------------------------------------------------------------------------
    print()
    print(f"Prêt à publier {tag} sur {repo} :")
    print(f"  serveur annoncé : {pack.get('server') or '(aucun)'}")
    print(f"  launcher annoncé : {(pack.get('launcher') or {}).get('version', '(aucun)')}")
    for f in files:
        print(f"  {f.name} ({f.stat().st_size / 1024 / 1024:.1f} Mo)")
    print(f"  branche {branch}" + (f", fusionnée dans {MAIN}" if branch != MAIN else "") + f", étiquette {tag}, push")
    if trial:
        print()
        print("Essai : rien n'est commité ni publié. Les numéros, la nouvelle et dist/ sont prêts ; "
              "git checkout -- minecraft/gradle.properties minecraft/news.json launcher/ValcombeLauncher.csproj "
              "les remet comme avant.")
        return
    if input(f"Publier {tag} pour tous les joueurs ? Tapez « oui » : ").strip().lower() != "oui":
        stop("rien n'a été commité ni publié (les numéros et la nouvelle restent modifiés).")

    # 5. Commit, fusion, étiquette, push ---------------------------------------------------------------------
    git("add", "--", *sorted(own))
    if git("diff", "--cached", "--name-only"):
        run(["git", "commit", "-q", "-m", f"Version {version}" + (f" : {title}" if title else "")])
    if branch != MAIN:
        run(["git", "push", "-q", "origin", branch])
        run(["git", "checkout", "-q", MAIN])
        run(["git", "pull", "-q", "--ff-only", "origin", MAIN])
        run(["git", "merge", "-q", "--no-edit", branch])
    run(["git", "tag", "-a", tag, "-m", f"Version {version}"])
    run(["git", "push", "-q", "origin", MAIN, tag])

    # 6. Version GitHub ----------------------------------------------------------------------------------------
    run(["gh", "release", "create", tag, "-R", repo, "--title", f"Les Cendres de Valcombe {version}",
         "--notes-file", notes_file, "--latest", *files])
    if branch != MAIN:
        run(["git", "checkout", "-q", branch])
        run(["git", "merge", "-q", "--ff-only", MAIN], check=False)

    # Ménage : dist/ ne garde que la version publiée.
    for old in list(DIST.glob("Valcombe-*.mrpack")) + list(DIST.glob("valcombe-*.jar")):
        if version not in old.name:
            old.unlink()
    print()
    print(f"Publié : https://github.com/{repo}/releases/tag/{tag}")
    print(f"Lien permanent du modpack : https://github.com/{repo}/releases/latest/download/Valcombe.mrpack")
    print(f"Lien permanent du launcher : https://github.com/{repo}/releases/latest/download/ValcombeLauncher.exe")
    print("Serveurs : page Serveur du launcher, « Mettre à jour et redémarrer ».")


if __name__ == "__main__":
    main()
