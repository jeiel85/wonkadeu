"""Plays One Card by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder> [play | shell]
Two parts that do not need each other (CI runs them side by side): "play" is the table itself; "shell" is what is around it (see tools/shell.py): the title and its pages, the pause, the ads, the release build. Without a part named, both.
Everything is read from what the screen tells a screen reader ("내 카드: 하트 7, 낼 수 있음", "바닥 하트 5, 낼 무늬 하트", "상대 곰, 카드 7장, 0승 0패")
and, in the debug build, from the app's own save. The one across the table takes about a second over each card, so the script waits for its own turn.
This part opens the table at once, without ads (--ez play true --ez ads false).
"""
import re, subprocess, sys, time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent)); import shell

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3]); PART = sys.argv[4] if len(sys.argv) > 4 else ""
PKG = "com.jeiel85.wonkadeu.debug"
OUT.mkdir(parents=True, exist_ok=True)
SUITS = ["스페이드", "하트", "다이아몬드", "클로버"]; RANKS = ["A", "2", "3", "4", "5", "6", "7", "8", "9", "10", "J", "Q", "K"]
def number(name): return 52 if name == "검은 조커" else 53 if name == "색 조커" else SUITS.index(name.split()[0]) * 13 + RANKS.index(name.split()[1])

def adb(*a, raw=False, wait=240):
    # A command the emulator never answers is named at once, instead of holding the whole run until its time is up.
    try: r = subprocess.run(["adb", *a], capture_output=True, check=True, timeout=wait).stdout
    except subprocess.TimeoutExpired: print(f"FAILED adb {' '.join(a)[:90]} gave no answer in {wait} s", flush=True); raise
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true") if PKG.endswith(".debug") else ""
def screen(tries=4):
    xml = sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml")
    # Another app of the emulator that hangs puts its dialog over the table: it is told to wait. A screen that could not be read is read again.
    m = re.search(r'text="Wait"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if m and tries: x0, y0, x1, y1 = map(int, m.groups()); sh(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}"); time.sleep(1); return screen(tries - 1)
    if "<node" not in xml and tries: time.sleep(.5); return screen(tries - 1)
    return xml
def tap(p, rest=.25): sh(f"input tap {int(p[0])} {int(p[1])}"); time.sleep(rest)
def check(ok, what, seconds=8):
    """ok may be a function: it is then asked again for a few seconds."""
    if callable(ok):
        end = time.time() + seconds; good = ok()
        while not good and time.time() < end: time.sleep(.4); good = ok()
        ok = good
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok:
        shot("failed"); xml = screen(); (OUT / "failed.xml").write_text(xml, "utf-8")
        print("on the screen:", said(xml)[:40], "| saved:", (kept() or {}).get("raw"), flush=True)
        raise SystemExit(what)
def said(xml=None): return re.findall(r'(?:text|content-desc)="([^"]+)"', xml or screen())
def nodes(xml):
    """Every thing on the screen that says something: its words, whether it can be touched now, and where it is."""
    out = []
    for n in re.findall(r"<node [^>]*>", xml):
        words = re.search(r'content-desc="([^"]+)"', n) or re.search(r'text="([^"]+)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if words and b: out.append({"says": words[1], "on": 'enabled="true"' in n, "box": tuple(int(v) for v in b.groups())})
    return out
def middle(b): return ((b[0] + b[2]) / 2, (b[1] + b[3]) / 2)
def around(box, xml):
    """The thing to touch that words are written on: the smallest thing around them that can be touched, or the words' own place if there is none.
    (What the screen tells of a button is two things: the button, which says nothing, and inside it its words, no larger than the letters.)"""
    found = None
    for n in re.findall(r"<node [^>]*>", xml):
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if not b or 'clickable="true"' not in n: continue
        c = tuple(int(v) for v in b.groups())
        if c[0] <= box[0] and c[1] <= box[1] and c[2] >= box[2] and c[3] >= box[3] and (found is None or (c[2] - c[0]) * (c[3] - c[1]) < (found[2] - found[0]) * (found[3] - found[1])): found = c
    return found or box
def find(words, xml=None, starts=False):
    """The middle of the thing that says exactly these words (or begins with them), or None."""
    n = next((n for n in nodes(xml or screen()) if (n["says"].startswith(words) if starts else n["says"] == words)), None)
    return middle(n["box"]) if n else None
def named(words, xml=None, starts=False): return find(words, xml, starts) is not None
def table(xml=None):
    """The table as the screen tells it: the one across, the deck, the pile, my cards, the button for taking cards, and whether the game is over."""
    xml = xml or screen(); all_ = nodes(xml); t = {"xml": xml, "cards": [], "take": None, "over": None}
    for n in all_:
        w = n["says"]
        if m := re.fullmatch(r"상대 (\S+), 카드 (\d+)장, (\d+)승 (\d+)패", w): t.update(them=m[1], theirs=int(m[2]), won=int(m[3]), lost=int(m[4]), who=middle(n["box"]))
        elif m := re.fullmatch(r"남은 카드 (\d+)장", w): t["deck"] = int(m[1])
        elif m := re.fullmatch(r"바닥 (.+?), (공격 (\d+)장|아무 카드나 낼 수 있음|낼 무늬 (\S+))", w): t.update(top=m[1], pending=int(m[3] or 0), wants=m[4])
        elif m := re.fullmatch(r"내 카드: (.+?)(, 낼 수 있음)?", w):
            # The cards lie one over the other: a card is touched on its own corner, which always shows.
            t["cards"].append({"name": m[1], "ok": bool(m[2]) and n["on"], "at": (n["box"][0] + 40, n["box"][1] + 70), "box": n["box"]})
        elif m := re.fullmatch(r"(?:(\d+)장|카드) 가져가기", w): t["take"] = {"n": int(m[1] or 0), "on": n["on"] and m[1] is not None, "at": middle(n["box"]), "box": around(n["box"], xml)}
        elif w in ("이겼어요", "졌어요"): t["over"] = w
    # (The panel at the end of a game lies over the pile, which a screen reader then no longer reaches: a game that is over is told by its panel alone.)
    return t if t["over"] or ("top" in t and "them" in t and t["take"]) else None
def kept():
    """What is written down (the debug build only): whose turn, the attack, the winner, the deck, the pile and both hands as numbers, and the record."""
    s = save(); m = re.search(r'name="game">([^<]*)<', s); r = re.search(r'name="record">([^<]*)<', s)
    if not m or not m[1].startswith("1;"): return None
    p = m[1].split(";"); cards = [[int(v) for v in part.split(".")] if part else [] for part in p[8:12]]
    rec = r[1].split(";") if r else ["1", "1", "0.0.0", "0.0.0"]
    return {"turn": int(p[2]), "pending": int(p[3]), "wants": int(p[4]), "winner": int(p[6]), "deck": cards[0], "pile": cards[1], "mine": cards[2], "theirs": cards[3], "raw": m[1],
            "level": int(rec[1]), "won": [int(v) for v in rec[2].split(".")], "lost": [int(v) for v in rec[3].split(".")]}
def home(): sh("input keyevent 3"); time.sleep(1)
def front(): sh(f"am start -W -n {PKG}/com.jeiel85.wonkadeu.ui.MainActivity --ez play true --ez ads false"); time.sleep(1)
def start(fresh=False):
    """Opens the table: as it was left, or `fresh` with nothing written down at all (the debug build only). Gives the table as it came up."""
    home(); sh(f"am force-stop {PKG}")
    if fresh: subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'rm -f shared_prefs/play.xml'"], check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.wonkadeu.ui.MainActivity --ez play true --ez ads false"); began = time.time(); t = table()
    while not t:
        if time.time() - began > 40: check(False, "the table came up")
        time.sleep(1); t = table()
    return t
def settle(seconds=60):
    """Waits until it is my turn or the game is over, and gives the table then."""
    end = time.time() + seconds; t = table()
    while time.time() < end and not (t and (t["over"] or t["take"]["on"])): time.sleep(.5); t = table()
    check(t is not None and (t["over"] or t["take"]["on"]), "it becomes my turn (or the game ends)"); return t
def move(t, sevens=False):
    """One move of mine: the first card that may be played (a 7 only if there is nothing else, or if `sevens`), or cards from the deck. Gives what was done."""
    k0 = kept(); can = [c for c in t["cards"] if c["ok"]]
    if not can:
        tap(t["take"]["at"])
        if k0: check(lambda: (k := kept()) and (len(k["mine"]) > len(k0["mine"]) or k["winner"] != -1), f"{t['take']['n']} cards are taken")
        return "take"
    seven = [c for c in can if c["name"].endswith(" 7")]; card = (seven if sevens and seven else [c for c in can if c not in seven] or can)[0]
    tap(card["at"])
    if card in seven and len(t["cards"]) > 1:
        # A 7 asks for the suit to follow: the one I hold most of.
        suits = []; end = time.time() + 8
        while not suits and time.time() < end: suits = [(int(m[2]), middle(n["box"]), m[1]) for n in nodes(screen()) if (m := re.fullmatch(r"(\S+), 내 손에 (\d+)장", n["says"]))]
        check(len(suits) == 4, f"a 7 asks which suit to follow: {[s[2] for s in suits]}"); best = max(suits); tap(best[1])
        if k0: check(lambda: (k := kept()) and number(card["name"]) not in k["mine"], f"{card['name']} is played, naming {best[2]}")
        return card["name"] + " → " + best[2]
    if k0: check(lambda: (k := kept()) and number(card["name"]) not in k["mine"] and number(card["name"]) in k["pile"] + k["deck"], f"{card['name']} goes onto the pile")
    return card["name"]
def game(most=400, until=None):
    """Plays until the game is over (or until `until` says so of the table at my turn). Gives the table at the end and how many moves were mine."""
    moves = 0; t = settle()
    while not t["over"] and moves < most and not (until and until(t)): move(t); moves += 1; t = settle()
    return t, moves

if PART in ("", "play"):
    adb("install", "-r", DEBUG)
    t = start(fresh=True); shot("1-new"); k = kept()
    check(k is not None and sorted(k["deck"] + k["pile"] + k["mine"] + k["theirs"]) == list(range(54)), "a new game has every card once")
    check(len(k["mine"]) == 7 and k["winner"] == -1 and t["them"] == "곰" and (t["won"], t["lost"]) == (0, 0), f"seven cards in my hand, the bear across, nothing won or lost: {t['them']} {len(k['mine'])}")
    t = settle(); check(len(t["cards"]) == len(kept()["mine"]) and sorted(number(c["name"]) for c in t["cards"]) == sorted(kept()["mine"]), "the screen shows the hand that is written down")

    # A card that does not fit cannot be played: nothing changes.
    no = next((c for c in t["cards"] if not c["ok"]), None)
    if no: before = kept()["raw"]; tap(no["at"], .8); check(kept()["raw"] == before, f"{no['name']} does not fit and stays in the hand")
    # The cards that the screen calls playable are the ones the rules allow on this pile.
    k = kept(); top = k["pile"][-1]
    def fits(card):
        joker = card >= 52; attack = lambda c: 7 if c == 53 else 5 if c == 52 else 3 if c % 13 == 0 else 2 if c % 13 == 1 else 0
        if k["pending"]: return attack(card) >= attack(top) and (joker or (top < 52 and (card % 13 == top % 13 or card // 13 == top // 13)))
        return joker or k["wants"] == -1 or card // 13 == k["wants"] or (top < 52 and card % 13 == top % 13)
    check(sorted(number(c["name"]) for c in t["cards"] if c["ok"]) == sorted(c for c in k["mine"] if fits(c)), f"the cards that stand up are the ones that fit: {[c['name'] for c in t['cards'] if c['ok']]} on {t['top']}")

    # A few moves, then the game is left and comes back as it was.
    for _ in range(3):
        if not t["over"]: move(t); t = settle()
    shot("2-playing"); k = kept()
    if not t["over"]:
        t2 = start(); k2 = kept(); check(k2["mine"] == k["mine"] and k2["pile"] == k["pile"] and sorted(number(c["name"]) for c in t2["cards"]) == sorted(k["mine"]), "left and opened again, the table is as it was")
        # The one across waits while the game is stopped: a card is taken (the turn passes) and the game is stopped in the same breath.
        # (If the emulator is too slow for that and the other has already moved, this is said and not counted as a failure.)
        t = settle()
        if not t["over"]:
            stop = find("잠깐 멈춤", t["xml"]); sh(f"input tap {int(t['take']['at'][0])} {int(t['take']['at'][1])}; input tap {int(stop[0])} {int(stop[1])}")
            check(lambda: named("계속하기"), "stopped right after a move"); k = kept()
            if k["turn"] == 1 and k["winner"] == -1:
                time.sleep(3); check(kept()["raw"] == k["raw"], "the one across waits while the game is stopped")
                tap(find("계속하기")); check(lambda: kept()["raw"] != k["raw"], "and moves once it goes on")
            else: print("skipped: the one across had moved before the game was stopped", flush=True); sh("input keyevent 4"); time.sleep(.5)

    # A whole game against the bear.
    t, moves = game(); shot("4-over"); k = kept()
    check(t["over"] is not None and k["winner"] in (0, 1), f"the game comes to an end after {moves} moves of mine: {t['over']}")
    check((t["over"] == "이겼어요") == (k["winner"] == 0) and (not k[("mine", "theirs")[k["winner"]]] or len(k[("theirs", "mine")[k["winner"]]]) >= 16), "who won is who is out of cards, or whose opponent holds sixteen")
    check(k["won"][0] + k["lost"][0] == 1 and k["won"][0] == (1 if k["winner"] == 0 else 0), f"the game is counted once: {k['won']} {k['lost']}")
    check(named(f"곰 상대로 {k['won'][0]}승 {k['lost'][0]}패"), "and the panel says so")
    start(); check(lambda: (table() or {}).get("over") == t["over"] and kept()["won"] == k["won"] and kept()["lost"] == k["lost"], "opened again, the game is still over and is not counted twice")
    tap(find("한 판 더")); check(lambda: (k2 := kept()) and k2["winner"] == -1 and len(k2["mine"]) == 7 and sorted(k2["deck"] + k2["pile"] + k2["mine"] + k2["theirs"]) == list(range(54)), "another game deals anew")
    check(kept()["raw"].split(";")[8:] != k["raw"].split(";")[8:], "with other cards")

    # Another one across the table is asked on the title: the game begun is dropped and not counted.
    def ask(who, level):
        """Goes to the title and begins a game with another of the three."""
        x = screen()
        if not named("처음 화면으로", x): tap(find("잠깐 멈춤", x)); check(lambda: named("처음 화면으로"), "the way to the title")
        tap(find("처음 화면으로")); check(lambda: named(who, starts=True) and named("설정"), "the title, with the three to play against"); time.sleep(.6); tap(find(who, starts=True), .8); shot("5-ask-" + str(level))
        tap(find("게임 시작")); check(lambda: (table() or {}).get("them") == who and kept()["level"] == level and kept()["winner"] == -1 and len(kept()["mine"]) >= 7, f"{who} sits across now, with a new game")
    move(settle()); settle(); k = kept(); ask("여우", 2); k2 = kept(); check(k2["won"] == k["won"] and k2["lost"] == k["lost"], "the dropped game is not counted")
    # A game against the fox, playing 7s whenever they fit, so that suits are named.
    t = settle(); done = 0
    while not t["over"] and done < 400: move(t, sevens=True); done += 1; t = settle()
    k = kept(); shot("6-fox"); check(t["over"] is not None and k["won"][1] + k["lost"][1] == 1 and k["won"][0] + k["lost"][0] == 1, f"a game against the fox is counted for the fox: {k['won']} {k['lost']}")
    ask("부엉이", 3)

    # Other shapes of screen: everything to touch stays on the screen.
    def inside(what, w, h, dp):
        """Nothing to touch is cut off: what a screen reader is told of a thing is only the part of it on the screen, so each must be as large as it is made (a card 46dp wide at least, the button 48dp tall)."""
        t = settle(); cards = [c["box"] for c in t["cards"]]; b = t["take"]["box"]
        cut = [c for c in cards if c[2] - c[0] < 44 * dp or c[3] - c[1] < 62 * dp or c[2] > w or c[3] > h] + ([b] if b[3] - b[1] < 46 * dp or b[2] - b[0] < 200 * dp or b[3] > h else [])
        shot(what.replace(" ", "-")); check(not cut and len(cards) == len(kept()["mine"]), f"{what}: every card and the button are whole on the screen ({len(cards)} cards; cut: {cut[:3]})")
    sh("wm size 720x1280; wm density 320"); time.sleep(2); inside("a small phone", 720, 1280, 2.0)
    sh("wm size reset; wm density reset; settings put system accelerometer_rotation 0; settings put system user_rotation 1"); time.sleep(3); inside("on its side", 2400, 1080, 2.625)
    sh("settings put system user_rotation 0"); time.sleep(3); sh("settings put system font_scale 1.3"); time.sleep(2); inside("large letters", 1080, 2400, 2.625)
    sh("settings put system font_scale 1.0"); time.sleep(1)
    # (Only this app's crashes: another app of the emulator may well have crashed meanwhile.)
    crashes = adb("logcat", "-b", "crash", "-d"); bad = [l for l in crashes.splitlines() if "com.jeiel85.wonkadeu" in l]
    check(not bad, f"nothing crashed: {bad[:3]}")

if PART in ("", "shell"):
    def begin(): move(settle())
    def finish(): t, n = game(); check(t["over"] is not None, f"the game comes to an end after {n} moves of mine")
    def released():
        global PKG
        PKG = "com.jeiel85.wonkadeu"; t = settle(); n = 0
        while not t["over"] and n < 5: move(t); n += 1; t = settle()
        check(n > 0, f"the release build plays: {n} moves of mine")
    shell.run(shell.Game(tag="wonkadeu", name="원카드", out=OUT, debug=DEBUG, release=RELEASE, how=["손에 든 카드를 먼저", "공격 카드"], rules="손에 든 카드를 먼저", begin=begin, finish=finish, again="한 판 더", counts=False,
                         playing=lambda xml: table(xml) is not None, released=released))
print("all good", flush=True)
