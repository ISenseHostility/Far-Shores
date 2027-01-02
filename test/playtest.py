#!/usr/bin/env python3
"""Builds the mod and tests it in the real game, on every version and loader. See README.md next to this file.

    python3 test/playtest.py --accept-eula                          everything
    python3 test/playtest.py --accept-eula --line 26.x --loader fabric --test parts --part ship
"""
import nbt
import argparse, concurrent.futures, fcntl, hashlib, itertools, json, os, re, shutil, signal, subprocess, sys, threading, time, uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / 'build' / 'playtest'
LINES = {'26.x': ['fabric', 'neoforge', 'forge'], '1.21.1': ['fabric', 'neoforge', 'forge'], '1.20.1': ['fabric', 'forge']}
JAVA = {'26.x': 25, '1.21.1': 21, '1.20.1': 17}

# What the game can play by itself (VoyageTest.java), and how many checks each part has at least. Fewer means that some were never reached.
PARTS = {'sea': 14, 'sail': 27, 'deep': 19, 'cargo': 26, 'storm': 53, 'ship': 45}
# The same on every loader, so these are only played on Fabric.
FABRIC_PARTS = {'jaw': 8, 'rough': 11, 'calm': 3, 'crew': 33}
# Pictures, for looking at. Not part of a full run.
PICTURES = {'hull': 0, 'wall': 0, 'harbor': 0, 'gale': 0, 'trench': 0, 'views': 0}
CREW = {'skipper': 7, 'mate': 12}

# The NeoForge that runs the Forge jar.
OLD_NEOFORGE = '1.20.1-47.1.106'
FABRIC_INSTALLER = '2.0.1'
# Said by the game and the loaders about any mod like this one, in any world.
HARMLESS = re.compile(r'Reference map .* could not be read|\[(voyage|currents|stage)\]|\{re:|TRANSFORMER/|mixin\[APP:|pl:mixin')

failures, notes = [], []
# What to put into the folder of each game: other mods, their settings, shaders.
beside = None
lock = threading.Lock()


def say(text):
    with lock:
        print(f'[{time.strftime("%H:%M:%S")}] {text}', flush=True)


def failed(what, log=None):
    entry = what + (f'\n    log: {log.relative_to(ROOT)}' if log else '')
    with lock:
        failures.append(entry)
    say(f'FAILED  {what}')
    return entry


def properties(line, loader):
    return dict(entry.split('=', 1) for entry in (ROOT / line / loader / 'gradle.properties').read_text().split() if '=' in entry)


def java(line):
    found = sorted(Path('/usr/lib/jvm').glob(f'*{JAVA[line]}*/bin/java'))
    if not found:
        sys.exit(f'Java {JAVA[line]} is not in /usr/lib/jvm')
    return str(found[0])


def gradle_env():
    return {**os.environ, 'JAVA_HOME': str(Path(java('26.x')).parent.parent)}


def rest():
    """Gradle keeps its memory for the next build. The games need it now."""
    subprocess.run(['./gradlew', '--stop'], cwd=ROOT, env=gradle_env(), capture_output=True)


def text_of(path):
    return re.sub(r'\x1b\[[0-9;]*m', '', path.read_text(errors='replace')) if path.exists() else ''


def complaints(log):
    """Errors and warnings that have to do with the mod."""
    found = []
    for entry in text_of(log).split('\n'):
        if re.search(r'farshores', entry, re.I) and re.search(r'ERROR|WARN|FATAL|Exception|^\s+at |^log_xml\t(error|warn|fatal)', entry) and not HARMLESS.search(entry):
            found.append(re.sub(r'^\[[^\]]*\] ', '', entry.strip())[:220])
    return list(dict.fromkeys(found))


def stop(process):
    try:
        os.killpg(process.pid, signal.SIGTERM)
        process.wait(5)
    except (ProcessLookupError, subprocess.TimeoutExpired):
        pass
    try:
        os.killpg(process.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    process.wait()


class Screen:
    """A screen of its own for one game. Two games on one screen take each other's keys."""

    def __enter__(self):
        ear, mouth = os.pipe()
        self.server = subprocess.Popen(['Xvfb', '-displayfd', str(mouth), '-screen', '0', '1280x720x24'], pass_fds=[mouth], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
        os.close(mouth)
        with os.fdopen(ear) as answer:
            self.name = ':' + answer.readline().strip()
        return self

    def __exit__(self, *_):
        stop(self.server)

    def env(self, own=None):
        quiet = OUT / 'xdg'
        quiet.mkdir(parents=True, exist_ok=True, mode=0o700)
        env = {**os.environ, **(own or {}), 'DISPLAY': self.name, 'XDG_RUNTIME_DIR': str(quiet), 'LIBGL_ALWAYS_SOFTWARE': '1', 'LP_NUM_THREADS': '2'}
        driver = next((path for path in ('/usr/share/vulkan/icd.d/lvp_icd.json', '/usr/share/vulkan/icd.d/lvp_icd.x86_64.json', '/opt/lavapipe/lvp_icd.json') if os.path.exists(path)), None)
        if driver:
            env['VK_ICD_FILENAMES'] = driver
        # 26.4 and newer draw with Vulkan, and only take a real graphics card unless told otherwise.
        env['JAVA_TOOL_OPTIONS'] = os.environ.get('JAVA_TOOL_OPTIONS', '') + ' -Drenderpearl.vulkan.allowcpudevice=true'
        return env

    def press(self, key):
        env = {**os.environ, 'DISPLAY': self.name}
        windows = subprocess.run(['xdotool', 'search', '--name', 'Minecraft'], env=env, capture_output=True, text=True).stdout.split()
        for command in (*([['windowfocus', windows[-1]]] if windows else []), ['mousemove', '640', '360'], ['key', key]):
            subprocess.run(['xdotool', *command], env=env, capture_output=True)
            time.sleep(0.5)


def settle(folder, distance):
    """The settings of a game that nobody sits in front of."""
    (folder / 'config').mkdir(parents=True, exist_ok=True)
    (folder / 'config' / 'fml.toml').write_text('earlyWindowControl = false\n')
    (folder / 'options.txt').write_text(f'renderDistance:{distance}\nsimulationDistance:5\nonboardAccessibility:false\ntutorialStep:none\nenableVsync:false\npauseOnLostFocus:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\n')


# ---- The jars

def build():
    shutil.rmtree(ROOT / 'build' / 'release', ignore_errors=True)
    say('Building the jars')
    log = OUT / 'build.log'
    with open(log, 'w') as out:
        code = subprocess.run(['./gradlew', 'release', '--max-workers=2'], cwd=ROOT, env=gradle_env(), stdout=out, stderr=subprocess.STDOUT).returncode
    if code:
        sys.exit(f'The build failed: see {log}')


def jar(folder, line, loader):
    found = sorted(folder.glob(f'far-shores-{loader}-{properties(line, loader)["minecraft_version"]}-*.jar')) or sorted(folder.glob(f'far-shores-{loader}-{line[:3]}*.jar'))
    if len(found) != 1:
        sys.exit(f'There should be one jar for {line} {loader} in {folder}, not {len(found)}. Run with --build.')
    return found[0]


def last_release():
    """The jars of the version that players have now, built from its own commit."""
    record = json.loads((ROOT / 'releases.json').read_text())
    version = max((version for version, entry in record.items() if entry['status'] == 'published'), key=lambda version: [int(n) for n in version.split('.')])
    entry = record[version]
    kept = OUT / 'last' / version
    if len(list(kept.glob('*.jar'))) < sum(map(len, LINES.values())):
        say(f'Building {version}, the last release, from {entry["commit"]}')
        source = OUT / 'last' / 'source'
        subprocess.run(['git', 'worktree', 'remove', '--force', str(source)], cwd=ROOT, capture_output=True)
        subprocess.run(['git', 'worktree', 'prune'], cwd=ROOT, check=True)
        subprocess.run(['git', 'worktree', 'add', '--detach', str(source), entry['commit']], cwd=ROOT, check=True, capture_output=True)
        log = OUT / 'build-last.log'
        with open(log, 'w') as out:
            code = subprocess.run(['./gradlew', 'release', '--max-workers=2'], cwd=source, env=gradle_env(), stdout=out, stderr=subprocess.STDOUT).returncode
        if code:
            sys.exit(f'The build of {version} failed: see {log}')
        kept.mkdir(parents=True, exist_ok=True)
        for path in (source / 'build' / 'release').glob('*.jar'):
            shutil.copy(path, kept)
        subprocess.run(['git', 'worktree', 'remove', '--force', str(source)], cwd=ROOT, check=True)
    return kept


# ---- Parts: the game plays by itself, with the tests built in

class Started:
    """How Gradle starts the game of one target, so that several can play at once without a Gradle next to each."""

    def __init__(self, line, loader):
        self.line, self.loader, self.name = line, loader, f'{line}-{loader}'
        self.home = OUT / 'started' / self.name
        self.built = ROOT / line / loader / 'build'
        shutil.rmtree(self.home, ignore_errors=True)
        settle(self.home / 'run', 5)
        self.run = str(self.home / 'run')
        log = OUT / f'started-{self.name}.log'
        with open(log, 'w') as out:
            process = subprocess.Popen(['./gradlew', '-Dorg.gradle.jvmargs=-Xmx2g', '--max-workers=2', f'-Ptargets={self.name}', '-Ppart=caught', f'-PrunDir={self.run}', f':{line}:{loader}:runClient'],
                                       cwd=ROOT, env=gradle_env(), stdout=out, stderr=subprocess.STDOUT)
            self.command = None
            while process.poll() is None and not self.command:
                self.look()
                time.sleep(0.1)
            process.wait()
        if not self.command:
            sys.exit(f'Gradle did not start the game of {self.name}: see {log}')
        # A copy, so that building something else does not pull the classes away from under a running game.
        for name in ('classes', 'resources', 'sourceSets'):
            if (self.built / name).is_dir():
                shutil.copytree(self.built / name, self.home / name)

    def look(self):
        for process in Path('/proc').glob('[0-9]*'):
            try:
                if os.readlink(process / 'cwd') != self.run or (process / 'comm').read_text().strip() != 'java':
                    continue
                command = (process / 'cmdline').read_bytes().decode().split('\0')[:-1]
                added = dict(entry.split('=', 1) for entry in (process / 'environ').read_bytes().decode().split('\0') if '=' in entry)
                # NeoForge keeps what it says to the game in a file.
                if not any('caught' in word or word.startswith('@') and 'caught' in Path(word[1:]).read_text() for word in command):
                    continue
                self.command, self.added = command, {key: value for key, value in added.items() if key not in os.environ and key != 'JAVA_HOME'}
                os.kill(int(process.name), signal.SIGKILL)
                return
            except OSError:
                continue

    def moved(self, text, part, run):
        text = text.replace('farshores.part=caught', f'farshores.part={part}').replace(self.run, str(run))
        for name in ('classes', 'resources', 'sourceSets'):
            text = text.replace(f'{self.built}/{name}', f'{self.home}/{name}')
        return text

    def play(self, part, extra=(), limit=900):
        """Plays one part. Gives back its log, and whether it ended by itself."""
        run = OUT / 'played' / f'{self.name}-{part}'
        shutil.rmtree(run, ignore_errors=True)
        settle(run, 12 if part in ('views', 'look') else 7)
        if beside and (beside / self.name).is_dir():
            shutil.copytree(beside / self.name, run, dirs_exist_ok=True)
        command = [self.moved(word, part, run) for word in self.command]
        for i, word in enumerate(command):
            # Some of it stands in files of its own.
            lead = '@' if word.startswith('@') else '-Dfabric.dli.config=' if word.startswith('-Dfabric.dli.config=') else None
            if lead:
                (run / f'started{i}.txt').write_text(self.moved(Path(self.command[i][len(lead):]).read_text(), part, run))
                command[i] = f'{lead}{run}/started{i}.txt'
        command = [word for word in command if not word.startswith('-Xmx')]
        command[1:1] = ['-Xmx2300m', '-XX:+UseParallelGC', '-XX:ParallelGCThreads=2', *extra]
        if part in CREW:
            command += ['--username', part.capitalize()]
        # Small, because no graphics card helps. The pictures are drawn large all the same.
        command += ['--width', '480', '--height', '270']
        log = run / 'log.txt'
        with Screen() as screen, open(log, 'w') as out:
            env = screen.env({key: self.moved(value, part, run) for key, value in self.added.items()})
            process = subprocess.Popen(command, cwd=run, env=env, stdout=out, stderr=subprocess.STDOUT, start_new_session=True)
            try:
                process.wait(limit)
                ended = True
            except subprocess.TimeoutExpired:
                ended = False
            stop(process)
        return log, ended


def judge(name, part, log, ended, least):
    """Reads a log. Says whether everything is as it should be, and gives back what is not."""
    text = text_of(log)
    good, wrong = len(re.findall(r'\] ok  ', text)), re.findall(r'\] WRONG (.*)', text)
    whole = '[stage] played to the end' in text
    what = f'{name} {part}: {good} ok, {len(wrong)} wrong'
    if wrong:
        return failed(what + ''.join(f'\n    WRONG {entry[:200]}' for entry in wrong[:8]), log)
    elif not whole and not ended and good >= least and re.search(r'Saving (worlds|chunks)', text):
        with lock:
            notes.append(f'{name} {part}: every check passed, but the game then hung while it saved the world (see "Known" in test/README.md)')
        say(f'passed  {what}, but it hung while saving')
    elif not whole:
        return failed(f'{what}, and it {"broke off" if ended else "never ended"}', log)
    elif good < least:
        return failed(f'{what}, but there should be at least {least}', log)
    elif bad := complaints(log):
        return failed(what + ''.join(f'\n    {entry}' for entry in bad[:6]), log)
    else:
        say(f'passed  {what}')
    return None


def play_parts(targets, only, jobs):
    todo = []
    for line, loader in targets:
        parts = {**PARTS, **(FABRIC_PARTS if loader == 'fabric' else {})}
        if only:
            parts = {part: least for part, least in {**PARTS, **FABRIC_PARTS, **PICTURES}.items() if part in only}
        if parts:
            todo.append((line, loader, parts))
    games = []
    for line, loader, parts in todo:
        say(f'Getting the game of {line} {loader} ready')
        games.append((Started(line, loader), parts))
    rest()

    def one(game, part, least):
        return judge(game.name, part, *game.play(part), least)

    # The long ones first, so that no single one is left over at the end.
    order = ['storm', 'sail', 'deep', 'jaw', 'cargo', 'rough']
    rounds = sorted(((game, part, least) for game, parts in games for part, least in parts.items()), key=lambda one: order.index(one[1]) if one[1] in order else 9)
    with concurrent.futures.ThreadPoolExecutor(jobs) as pool:
        results = [done.result() for done in [pool.submit(one, *each) for each in rounds]]
    # Games that play next to each other can leave one so little time that a boat gets away.
    # A mistake in the mod is still there when that part plays alone.
    again = [(*each, entry) for each, entry in zip(rounds, results) if entry]
    if jobs > 1 and len(again) <= 4:
        for game, part, least, entry in again:
            say(f'Playing {game.name} {part} once more, alone')
            played = OUT / 'played' / f'{game.name}-{part}'
            first = OUT / 'played' / f'{game.name}-{part}-first'
            shutil.rmtree(first, ignore_errors=True)
            played.rename(first)
            failures.remove(entry)
            if not one(game, part, least):
                notes.append(f'{game.name} {part} only passed the second time, alone. The first time:\n    ' + entry.replace(f'{played.name}/', f'{first.name}/'))
    return {game.name: game for game, _ in games}


# ---- Real servers

ports = itertools.count(25700)


def download(url, to):
    if not to.exists():
        to.parent.mkdir(parents=True, exist_ok=True)
        for attempt in range(4):
            if subprocess.run(['curl', '-fsSL', '-m', '300', '-o', f'{to}.part', url]).returncode == 0:
                os.rename(f'{to}.part', to)
                return to
            time.sleep(20 * (attempt + 1))
        sys.exit(f'Could not download {url}')
    return to


class Server:
    """A dedicated server, installed the way anyone would, with a finished jar."""

    def __init__(self, line, loader, purpose='jars'):
        self.line, self.loader, self.name = line, loader, f'{line}-{loader}'
        # NeoForge for 1.20.1 has no jar of its own.
        self.built_for = 'forge' if self.name == '1.20.1-neoforge' else loader
        self.versions = properties(line, self.built_for)
        self.minecraft = self.versions['minecraft_version']
        self.home = OUT / 'servers' / f'{self.name}-{purpose}'
        self.port = next(ports)
        self.process, self.lines = None, []
        self.install()

    def install(self):
        mc, versions = self.minecraft, self.versions
        self.home.mkdir(parents=True, exist_ok=True)
        if self.loader == 'fabric':
            self.launcher = f'fabric:{mc}:{versions["loader_version"]}'
            download(f'https://meta.fabricmc.net/v2/versions/loader/{mc}/{versions["loader_version"]}/{FABRIC_INSTALLER}/server/jar', self.home / f'launch-{mc}-{versions["loader_version"]}.jar')
            api = versions['fabric_api_version']
            self.needs = [download(f'https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{api}/fabric-api-{api}.jar', OUT / 'downloads' / f'fabric-api-{api}.jar')]
            self.start_with = ['-jar', f'launch-{mc}-{versions["loader_version"]}.jar']
            return
        if self.loader == 'forge':
            version, where = f'{mc}-{versions["forge_version"]}', 'https://maven.minecraftforge.net/net/minecraftforge/forge/{0}/forge-{0}-installer.jar'
        elif self.name == '1.20.1-neoforge':
            version, where = OLD_NEOFORGE, 'https://maven.neoforged.net/releases/net/neoforged/forge/{0}/forge-{0}-installer.jar'
        else:
            version, where = versions['neo_version'], 'https://maven.neoforged.net/releases/net/neoforged/neoforge/{0}/neoforge-{0}-installer.jar'
        self.launcher, self.needs = f'{self.loader}::{version}', []
        installer = download(where.format(version), OUT / 'downloads' / f'{self.loader}-{version}.jar')
        whole = self.home / 'installed.txt'
        for attempt in range(4):
            if whole.exists() and whole.read_text() == version:
                break
            # Whatever is there may be half of one, or an older version.
            shutil.rmtree(self.home / 'libraries', ignore_errors=True)
            with open(self.home / 'install.log', 'w') as out:
                if subprocess.run([java(self.line), '-jar', str(installer), '--installServer'], cwd=self.home, stdout=out, stderr=subprocess.STDOUT).returncode == 0:
                    whole.write_text(version)
                    break
            time.sleep(20 * (attempt + 1))
        found = list(self.home.glob(f'libraries/net/*/*/{version}/unix_args.txt'))
        if not whole.exists() or not found:
            raise RuntimeError(f'could not install the server: see {self.home}/install.log')
        self.start_with = [f'@{found[0].relative_to(self.home)}']

    def start(self, mod, world, players=()):
        shutil.rmtree(self.home / 'mods', ignore_errors=True)
        (self.home / 'mods').mkdir()
        for path in [mod, *self.needs]:
            shutil.copy(path, self.home / 'mods')
        (self.home / 'eula.txt').write_text('eula=true\n')
        (self.home / 'server.properties').write_text(
            f'level-name={world}\nlevel-seed=farshores\nserver-port={self.port}\nonline-mode=false\nenforce-secure-profile=false\nwhite-list=false\n'
            'view-distance=6\nsimulation-distance=4\nmax-tick-time=-1\nspawn-protection=0\npause-when-empty-seconds=-1\n')
        (self.home / 'ops.json').write_text(json.dumps([{'uuid': str(offline(player)), 'name': player, 'level': 4, 'bypassesPlayerLimit': False} for player in players]))
        self.log = self.home / f'{world}-{mod.stem}.txt'
        self.lines = []
        self.process = subprocess.Popen([java(self.line), '-Xmx1500m', *self.start_with, 'nogui'], cwd=self.home, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace', start_new_session=True)
        threading.Thread(target=self.listen, args=(self.process, self.lines, open(self.log, 'w')), daemon=True).start()
        return self.wait(r'Done \(', 0, 300) is not None

    @staticmethod
    def listen(process, lines, log):
        with log:
            for entry in process.stdout:
                lines.append(entry.rstrip())
                log.write(entry)
                log.flush()

    def wait(self, pattern, since, seconds):
        end = time.time() + seconds
        while time.time() < end:
            for entry in self.lines[since:]:
                if re.search(pattern, entry):
                    return entry
            if self.process.poll() is not None:
                return None
            time.sleep(0.1)
        return None

    def ask(self, command, answer=r'.', seconds=60):
        """Gives a command, and gives back the first line after it that fits."""
        since = len(self.lines)
        try:
            self.process.stdin.write(command + '\n')
            self.process.stdin.flush()
        except OSError:
            return ''
        return re.sub(r'^(\[[^\]]*\]:? ?)+(System chat: )?', '', self.wait(answer, since, seconds) or '')

    def data(self, what):
        return self.ask(f'data get {what}', r'has the following|No entity|not a block entity|Found no').split('data: ', 1)[-1]

    def end(self):
        """Stops it. Not right away: a 1.21.1 server that is still making land can hang while it saves, also without this mod."""
        self.ask('save-all flush', r'Saved the game', 120)
        time.sleep(10)
        self.ask('stop', r'Stopping')
        try:
            return self.process.wait(90) == 0
        except subprocess.TimeoutExpired:
            stop(self.process)
            return False


def offline(player):
    """The id that a server without accounts gives a player."""
    return uuid.UUID(bytes=hashlib.md5(f'OfflinePlayer:{player}'.encode()).digest(), version=3)


def mod_items():
    return sorted(path.stem for path in (ROOT / '26.x/common/src/main/resources/assets/farshores/items').glob('*.json'))


def test_jar(line, loader, old_jars, new_jars, pictures):
    name, server = f'{line} {loader}', None
    bad = []

    def expect(truth, what):
        if not truth:
            bad.append(what)
        return truth

    try:
        server = Server(line, loader)
        for world in ('old', 'new'):
            shutil.rmtree(server.home / world, ignore_errors=True)
        new = jar(new_jars, line, server.built_for)

        # A world of the last release, with one of everything in it, opened in this one.
        before, spot = {}, None
        if old_jars:
            if not expect(server.start(jar(old_jars, line, server.built_for), 'old'), 'the last release should start'):
                raise RuntimeError('no server')
            spot = furnish(server, expect, last=True)
            time.sleep(3)
            before = remember(server, spot)
            expect(all(before.values()), f'the last release should have it all: {before}')
            expect(server.end(), 'the last release should stop by itself')
            if expect(server.start(new, 'old'), 'an old world should open'):
                time.sleep(5)
                after = remember(server, spot)
                for what, was in before.items():
                    expect(after[what] == was, f'{what} should still be the same in an old world:\n        was {was[:300]}\n        now {after[what][:300]}')
                expect(server.end(), 'the server with the old world should stop by itself')
                bad.extend(complaints(server.log))

        # A new world, with a real game in it.
        if not expect(server.start(new, 'new'), 'a new world should open'):
            raise RuntimeError('no server')
        spot = furnish(server, expect)
        for place in ('lantern_isle', 'castaway_cay', 'choir_stones', 'trench'):
            answer = server.ask(f'locate structure farshores:{place}', r'nearest|Could not|no structure')
            expect('nearest' in answer, f'/locate should find a {place}: {answer}')
        expect(server.ask('farshores storm where', r'torm'), '/farshores storm where should answer')
        expect('false' in server.ask('gamerule farshores:storms false', r'ame ?rule'), 'storms should have a game rule')
        client = Client(server, new)
        with Screen() as screen:
            client.start(screen)
            if expect(client.joined(), 'the game should join the server'):
                x, z = spot
                for command in ('gamemode spectator Tester', 'time set noon', 'weather clear', f'tp Tester {x - 11} 156 {z - 11} -45 15'):
                    server.ask(command)
                time.sleep(15)
                picture = pictures / f'{line}-{loader}.png'
                subprocess.run(['import', '-window', 'root', '-display', screen.name, str(picture)], capture_output=True)
                expect(client.process.poll() is None, 'the game should keep running')
                # The creative inventory makes a stack of everything there is, and is the first thing many players open.
                server.ask('gamemode creative Tester')
                time.sleep(2)
                screen.press('e')
                time.sleep(12)
                subprocess.run(['import', '-window', 'root', '-display', screen.name, str(pictures / f'{line}-{loader}-items.png')], capture_output=True)
                expect(client.process.poll() is None, 'the game should keep running with the creative inventory open')
            client.end()
        bad.extend(complaints(client.log))
        # Some seconds without anyone, or what the player was looking at is still being made.
        expect(server.end(), 'the server should stop by itself')
        bad.extend(complaints(server.log))
        if bad:
            bad.append(f'its game: {client.log.relative_to(ROOT)}')
    except RuntimeError as trouble:
        bad.append(str(trouble))
    finally:
        if server and server.process and server.process.poll() is None:
            stop(server.process)
    if bad:
        failed(f'{name} finished jar:' + ''.join(f'\n    {entry}' for entry in bad), server.log if server else None)
    else:
        say(f'passed  {name} finished jar: {"an old world, " if old_jars else ""}a new world, and a game on the server')


def furnish(server, expect, last=False):
    """Puts one of everything into a world, next to a harbor. The last release may lack an item: it can be new, or was broken."""
    answer = server.ask('locate structure farshores:harbor', r'nearest|Could not|no structure', 120)
    found = re.search(r'\[(-?\d+), ~, (-?\d+)\]', answer)
    if not expect(found, f'/locate should find a harbor: {answer}'):
        raise RuntimeError('no harbor')
    x, z = int(found[1]), int(found[2])
    server.ask(f'forceload add {x - 48} {z - 48} {x + 48} {z + 48}', r'orce load|already')
    for _ in range(60):
        if 'has the following' in server.ask(f'data get entity @e[type=farshores:harbormaster,limit=1,sort=nearest,x={x},y=64,z={z}]', r'has the following|No entity'):
            break
        time.sleep(1)
    # A pool in the air, so that there is always room for a ship, and nothing else in the picture.
    server.ask(f'fill {x - 6} 148 {z - 9} {x + 6} 149 {z + 9} minecraft:smooth_sandstone', r'filled|No blocks|not loaded')
    server.ask(f'fill {x - 5} 149 {z - 8} {x + 5} 149 {z + 8} minecraft:water', r'filled|No blocks|not loaded')
    answer = server.ask(f'summon farshores:ship {x} 150 {z} {{Tags:["kept"],Planks:48,Logs:6,Wool:16,SailColor:"blue",Hold:1b,Lamp:1b}}', r'Summoned|Unable|Expected|nvalid')
    expect('Summoned' in answer, f'there should be a ship: {answer}')
    for i, item in enumerate(mod_items()):
        chest = f'{x + i // 27 * 2} 210 {z}'
        if i % 27 == 0:
            server.ask(f'setblock {chest} minecraft:chest', r'Changed|Could not')
        answer = server.ask(f'item replace block {chest} container.{i % 27} with farshores:{item}', r'Replaced|Unknown|No such|not a|Expected|Could not')
        expect(last or 'Replaced' in answer, f'there should be an item called {item}: {answer}')
    return x, z


def remember(server, spot):
    x, z = spot
    kept = {'the ship': ' '.join(server.data(f'entity @e[type=farshores:ship,tag=kept,limit=1] {what}') for what in ('Planks', 'Logs', 'Wool', 'SailColor', 'Hold', 'Lamp', 'UUID'))}
    kept['the harbormaster'] = server.data(f'entity @e[type=farshores:harbormaster,limit=1,sort=nearest,x={x},y=64,z={z}] UUID')
    for i in range(0, len(mod_items()), 27):
        kept[f'chest {i // 27 + 1}'] = server.data(f'block {x + i // 27 * 2} 210 {z} Items')
    return kept


class Client:
    """The real game, installed and started by a launcher, with the finished jar in its mods folder."""

    installing = threading.Lock()

    def __init__(self, server, mod):
        self.server = server
        self.home = OUT / 'games' / server.name
        shutil.rmtree(self.home, ignore_errors=True)
        settle(self.home, 6)
        (self.home / 'mods').mkdir()
        for path in [mod, *server.needs]:
            shutil.copy(path, self.home / 'mods')
        self.log = self.home / 'log.txt'
        self.command = ['portablemc', '--main-dir', str(OUT / 'launcher'), '--output', 'machine', 'start', server.launcher, '--mc-dir', str(self.home), '--bin-dir', str(OUT / 'launcher' / 'bin'), '--jvm', java(server.line)]
        # One at a time: they share their downloads.
        with self.installing:
            for attempt in range(4):
                with open(self.home / 'install.txt', 'w') as out:
                    if subprocess.run([*self.command, '--dry'], stdout=out, stderr=subprocess.STDOUT).returncode == 0:
                        return
                time.sleep(20 * (attempt + 1))
        raise RuntimeError(f'could not install the game: see {self.home}/install.txt')

    def start(self, screen):
        command = [*self.command, '--fetch-exclude-all', '--jvm-arg=-Xmx2300m', '--username', 'Tester', '--uuid', str(offline('Tester')), '--resolution', '1280x720', '--join-server', 'localhost', '--join-server-port', str(self.server.port), self.server.launcher]
        command.remove(self.server.launcher)
        self.process = subprocess.Popen(command, cwd=self.home, env=screen.env(), stdout=open(self.log, 'w'), stderr=subprocess.STDOUT, start_new_session=True)

    def joined(self):
        end = time.time() + 240
        while time.time() < end and self.process.poll() is None:
            if any('Tester joined the game' in entry for entry in self.server.lines):
                time.sleep(8)
                return self.process.poll() is None
            time.sleep(0.5)
        return False

    def end(self):
        stop(self.process)


# ---- Worlds that move to a newer version of the game

# How each version writes the same things down. Mary is a ship in a bottle, and the sword is worn and has a name.
OLD_MARY = """{ShipPlans:{planks:"minecraft:birch_planks",logs:"minecraft:oak_log",sail:"red",hold:0b,lamp:1b,name:'{"text":"Mary"}'}}"""
MARY = '{planks:"minecraft:birch_planks",logs:"minecraft:oak_log",sail:"red",hold:0b,lamp:1b,name:{text:"Mary"}}'
WRITTEN = {
    '1.20.1': {
        'bottle': f'farshores:ship_in_a_bottle{OLD_MARY}',
        'crate': 'farshores:fresh_cargo{Cargo:{origin:5L,destination:9L,dock:[I;100,64,200],pay:7,fresh_for:5000,since:12L}}',
        'compass': 'farshores:heart_compass{Island:{X:300,Y:64,Z:400}}',
        'hold': """{Slot:0b,id:"minecraft:cobblestone",Count:64b},{Slot:1b,id:"minecraft:diamond_sword",Count:1b,tag:{Damage:7,display:{Name:'{"text":"Pike"}'}}},"""
                f'{{Slot:2b,id:"farshores:ship_in_a_bottle",Count:1b,tag:{OLD_MARY}}}',
    },
    '1.21.1': {
        'bottle': f'farshores:ship_in_a_bottle[farshores:ship_plans={MARY}]',
        'crate': 'farshores:fresh_cargo[farshores:cargo={origin:5L,destination:9L,dock:[I;100,64,200],pay:7,fresh_for:5000,since:12L}]',
        'compass': 'farshores:heart_compass[lodestone_tracker={target:{pos:[I;300,64,400],dimension:"minecraft:overworld"},tracked:0b}]',
        'hold': """{Slot:0b,id:"minecraft:cobblestone",count:64},{Slot:1b,id:"minecraft:diamond_sword",count:1,components:{"minecraft:damage":7,"minecraft:custom_name":'{"text":"Pike"}'}},"""
                f'{{Slot:2b,id:"farshores:ship_in_a_bottle",count:1,components:{{"farshores:ship_plans":{MARY}}}}}',
    },
}
MOVES = [('1.20.1', '1.21.1'), ('1.20.1', '26.x'), ('1.21.1', '26.x'), ('1.20.1', '1.21.1', '26.x')]
# What a player has found, in numbers that are easy to recognize.
VOYAGE = {'visited': [11, 12, 13], 'charted': [14], 'bottles': 15, 'deliveries': 16, 'harbor': 1}


def leave(server, line, world):
    """Makes a world in an older version, with everything in it that the mod writes down somewhere."""
    written, sailor = WRITTEN[line], offline('Sailor').int
    owner = ','.join(str(((sailor >> shift & 0xFFFFFFFF) ^ 0x80000000) - 0x80000000) for shift in (96, 64, 32, 0))
    for command, answer in (
        ('forceload add 0 0 15 15', r'orce load|already'),
        ('setblock 8 200 8 minecraft:chest', r'Changed'),
        *((f'item replace block 8 200 8 container.{i} with {written[what]}', r'Replaced') for i, what in enumerate(('bottle', 'crate', 'compass'))),
        ('fill 0 148 0 15 149 15 minecraft:smooth_sandstone', r'filled'),
        ('fill 1 149 1 14 149 14 minecraft:water', r'filled'),
        (f'summon farshores:ship 8 150 8 {{Tags:["kept"],Planks:48,Logs:6,Wool:16,SailColor:"blue",Hold:1b,Lamp:1b,Owner:[I;{owner}],CustomName:\'{{"text":"Nell"}}\',Items:[{written["hold"]}]}}', r'Summoned'),
        (f'summon minecraft:chest_minecart 4 210 4 {{NoGravity:1b,Tags:["cart"],Passengers:[{{id:"farshores:harbormaster",NoAI:1b,Tags:["rider"]}}],Items:[{written["hold"]}]}}', r'Summoned'),
        ('gamerule farshores:storms false', r'ame ?rule'),
        ('farshores storm', r'storm'),
    ):
        answered = server.ask(command, answer + r'|nknown|xpected|Unable|nvalid|Could not|No blocks')
        if not re.search(answer, answered):
            raise RuntimeError(f'{command[:60]}: {answered}')
    time.sleep(3)
    if not server.end():
        raise RuntimeError('the old server did not stop by itself')
    # What a player found, as the mod itself would have saved it, and a player who stopped playing at the helm.
    home = server.home / world
    version = {'1.20.1': 3465, '1.21.1': 3955}[line]
    longs = lambda found: [nbt.long(one) for one in found]
    nbt.write(home / 'data' / 'farshores_voyages.dat', {'DataVersion': version, 'data': {'data': {str(offline(name)): {
        **VOYAGE, 'visited': longs(VOYAGE['visited']), 'charted': longs(VOYAGE['charted']), 'harbor': nbt.byte(1)} for name in ('Sailor', 'Tester')}}})
    size = {'Count': nbt.byte(64)} if line == '1.20.1' else {'count': 64}
    stones = lambda slot: {'Slot': nbt.byte(slot), 'id': 'minecraft:cobblestone', **size}
    place = [nbt.double(8.5), nbt.double(150), nbt.double(8.5)]
    nbt.write(home / 'playerdata' / f'{offline("Tester")}.dat', {
        'DataVersion': version, 'Pos': place, 'Dimension': 'minecraft:overworld', 'playerGameType': 0, 'Inventory': [stones(3)],
        'RootVehicle': {'Attach': nbt.Ints([1, 2, 3, 4]), 'Entity': {
            'id': 'farshores:ship', 'UUID': nbt.Ints([1, 2, 3, 4]), 'Pos': [nbt.double(8.5), nbt.double(300), nbt.double(8.5)], 'NoGravity': nbt.byte(1),
            'Planks': 48, 'Logs': 6, 'Wool': 16, 'Hold': nbt.byte(1), 'Tags': ['hers'], 'Items': [stones(0)]}}})


def arrived(server, world, expect):
    """Looks whether it all came along."""
    def holds(what, *parts):
        found = server.data(what)
        for part in parts:
            expect(re.search(part, found), f'{what} should have {part}: {found[:900]}')

    time.sleep(5)
    sword = (r'"minecraft:damage": 7', r'"minecraft:custom_name": .{0,12}Pike')
    hold = (r'count: 64', *sword)
    holds('entity @e[tag=kept,limit=1] Items', *hold)
    holds('entity @e[tag=cart,limit=1] Items', *hold)
    holds('entity @e[tag=rider,limit=1] UUID', r'I;')
    holds('entity @e[tag=kept,limit=1]', r'Planks: 48', r'Logs: 6', r'Wool: 16', r'SailColor: "blue"', r'Hold: 1b')
    named = server.ask('execute as @e[tag=kept,limit=1] run me aye', r'aye')
    expect(named.startswith('* Nell aye'), f'the ship should still be called Nell: {named}')
    ruled = server.ask('gamerule farshores:storms', r'ame ?rule')
    expect(ruled.endswith('false'), f'there should still be no storms: {ruled}')
    server.ask('farshores storm where', r'storm')


def test_moves(loader, jars):
    bad, left, server = [], {}, None

    def expect(truth, what):
        if not truth:
            bad.append(what)
        return truth

    def open_world(line, world, from_world=None):
        server = Server(line, loader, 'moves')
        shutil.rmtree(server.home / world, ignore_errors=True)
        if from_world:
            shutil.copytree(from_world, server.home / world)
        if not server.start(jar(jars, line, server.built_for), world, ['Tester']):
            raise RuntimeError(f'the server of {line} did not start: {server.log.relative_to(ROOT)}')
        return server

    try:
        for line in WRITTEN:
            server = open_world(line, line)
            leave(server, line, line)
            left[(line,)] = server.home / line
        for path in MOVES:
            way, line = ' to '.join(path), path[-1]
            first = len(bad)
            server = open_world(line, '-'.join(path), left[path[:-1]])
            arrived(server, '-'.join(path), expect)
            # One real player for each version, in the world that came the furthest.
            if path in (MOVES[0], MOVES[3]):
                client = Client(server, jar(jars, line, server.built_for))
                with Screen() as screen:
                    client.start(screen)
                    if expect(client.joined(), 'the game should join the server'):
                        for what in ('entity Tester Inventory', 'entity @e[tag=hers,limit=1] Items'):
                            found = server.data(what)
                            expect('count: 64' in found, f'{what} should have a whole stack: {found[:300]}')
                        for i in range(3):
                            server.ask(f'item replace entity Tester hotbar.{i} from block 8 200 8 container.{i}', r'Replaced')
                        time.sleep(3)
                        found = server.data('entity Tester Inventory')
                        for part in (r'"farshores:ship_plans": \{.*Mary', r'"farshores:cargo": \{.*pay: 7', r'"minecraft:lodestone_tracker": \{.*300, 64, 400'):
                            expect(re.search(part, found), f'what they carry should have {part}: {found[:900]}')
                        expect('custom_data' not in found, f'nothing should be left in the old place: {found[:900]}')
                        expect(client.process.poll() is None, 'the game should keep running')
                    client.end()
                bad.extend(complaints(client.log))
            expect(server.end(), 'the server should stop by itself')
            # The NeoForge of 1.20.1 gave the files of every mod a name that newer ones do not know.
            bad.extend(entry for entry in complaints(server.log) if 'Missing data pack mod:' not in entry)
            home = server.home / '-'.join(path)
            left[path] = home
            def saved(name):
                kept = home / f'dimensions/minecraft/overworld/data/farshores/{name}.dat' if line == '26.x' else home / f'data/farshores_{name}.dat'
                found = nbt.read(kept)['data'] if kept.exists() else {}
                return found if line == '26.x' else found.get('data', {})

            expect(len(saved('storms').get('called', [])) == 1, f'the storm that was called up should still blow: {saved("storms")}')
            found = saved('voyages').get(str(offline('Sailor')), {})
            expect({key: sorted(found.get(key, [])) if isinstance(value, list) else found.get(key) for key, value in VOYAGE.items()} == VOYAGE, f'what a player found should be kept: {found}')
            expect(found.get('ship', {}).get('name') == 'Nell', f'the pipe should still know the ship: {found}')
            bad[first:] = [f'{way}: {entry}' for entry in bad[first:]]
    except RuntimeError as trouble:
        bad.append(str(trouble))
    finally:
        if server and server.process and server.process.poll() is None:
            stop(server.process)
    if bad:
        failed(f'{loader} moving to a newer version:' + ''.join(f'\n    {entry}' for entry in bad), server.log if server else None)
    else:
        say(f'passed  {loader} moving to a newer version: {len(MOVES)} ways')


# ---- Two players on one ship

def play_crew(line, game, new_jars):
    server = Server(line, 'fabric', 'crew')
    shutil.rmtree(server.home / 'crew', ignore_errors=True)
    shared = OUT / 'crew' / line
    shutil.rmtree(shared, ignore_errors=True)
    shared.mkdir(parents=True)
    if not server.start(jar(new_jars, line, 'fabric'), 'crew', ['Skipper', 'Mate']):
        failed(f'{line} two players: the server did not start', server.log)
        return
    late = next(ports)
    # The mate plays over a slow and uneven line.
    slow = subprocess.Popen([sys.executable, str(ROOT / 'test' / 'slowline.py'), str(late), str(server.port), '90', '40'], start_new_session=True)
    try:
        with concurrent.futures.ThreadPoolExecutor(2) as pool:
            both = [(part, pool.submit(game.play, part, [f'-Dfarshores.shared={shared}', f'-Dfarshores.address=localhost:{port}'], 400)) for part, port in (('skipper', server.port), ('mate', late))]
            for part, played in both:
                judge(f'{line}-fabric', part, *played.result(), CREW[part])
    finally:
        stop(slow)
        if not server.end():
            failed(f'{line} two players: the server did not stop by itself', server.log)
    if bad := complaints(server.log):
        failed(f'{line} two players:' + ''.join(f'\n    {entry}' for entry in bad[:6]), server.log)


# ---- All of it

def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--accept-eula', action='store_true', help='you agree to https://aka.ms/MinecraftEULA for the servers this starts')
    parser.add_argument('--build', action='store_true', help='build the jars first, also when only a part is tested')
    parser.add_argument('--line', action='append', choices=list(LINES), help='only this version')
    parser.add_argument('--loader', action='append', choices=['fabric', 'neoforge', 'forge'], help='only this loader')
    parser.add_argument('--test', action='append', choices=['parts', 'jars', 'moves', 'crew'], help='only this kind of test')
    parser.add_argument('--part', action='append', choices=[*PARTS, *FABRIC_PARTS, *PICTURES], help='only this part, on every loader. Also for the ones that take pictures')
    parser.add_argument('--jobs', type=int, default=3, help='how many games may play at once (3)')
    parser.add_argument('--beside', type=Path, help='a folder with one called <version>-<loader> for each build, to copy into the game: other mods in mods, and their settings. Only with --part')
    given = parser.parse_args()
    global beside
    beside = given.beside and given.beside.resolve()
    if beside and not given.part:
        sys.exit('--beside only works with --part')
    tests = given.test or (['parts'] if given.part else ['parts', 'jars', 'moves', 'crew'])
    lines, loaders = given.line or list(LINES), given.loader or ['fabric', 'neoforge', 'forge']
    whole = not (given.line or given.loader or given.test or given.part)
    if {'jars', 'moves', 'crew'} & set(tests) and not given.accept_eula:
        sys.exit('The servers only start with --accept-eula. It means that you agree to https://aka.ms/MinecraftEULA')
    for tool in ['Xvfb'] + (['portablemc', 'curl', 'import', 'xdotool'] if {'jars', 'moves'} & set(tests) else []):
        if not shutil.which(tool):
            sys.exit(f'{tool} is not installed. test/README.md says what this needs.')

    begun = time.time()
    OUT.mkdir(parents=True, exist_ok=True)
    alone = open(OUT / 'lock', 'w')
    try:
        fcntl.flock(alone, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except OSError:
        sys.exit('Another run is going on in this folder. Two of them would get in each other\'s way.')
    version = re.search(r'^mod_version=(.*)$', (ROOT / 'gradle.properties').read_text(), re.M)[1].strip()
    release = ROOT / 'build' / 'release'
    if whole or given.build or ('parts' not in tests and not list(release.glob(f'*-{version}.jar'))):
        build()
    targets = [(line, loader) for line in lines for loader in LINES[line] if loader in loaders]
    games = {}
    if 'parts' in tests:
        games = play_parts(targets, given.part, given.jobs)
    if 'jars' in tests:
        old = last_release()
        rest()
        pictures = OUT / 'pictures'
        pictures.mkdir(exist_ok=True)
        pairs = [(line, loader) for line in lines for loader in ('fabric', 'neoforge', 'forge') if loader in loaders]
        with concurrent.futures.ThreadPoolExecutor(2) as pool:
            for done in [pool.submit(test_jar, line, loader, old, release, pictures) for line, loader in pairs]:
                done.result()
    if 'moves' in tests:
        # Through every version, so --line does not matter here.
        rest()
        with concurrent.futures.ThreadPoolExecutor(2) as pool:
            for done in [pool.submit(test_moves, loader, release) for loader in loaders]:
                done.result()
    if 'crew' in tests and 'fabric' in loaders:
        for line in lines:
            game = games.get(f'{line}-fabric') or Started(line, 'fabric')
            rest()
            try:
                play_crew(line, game, release)
            except RuntimeError as trouble:
                failed(f'{line} two players: {trouble}')

    print(f'\n{version}, {"everything" if whole else "a part of it"}, in {(time.time() - begun) / 60:.0f} minutes')
    for note in notes:
        print(f'Note: {note}')
    if failures:
        print(f'{len(failures)} failed:\n\n' + '\n\n'.join(failures))
        sys.exit(1)
    print('Everything passed.')


if __name__ == '__main__':
    main()
