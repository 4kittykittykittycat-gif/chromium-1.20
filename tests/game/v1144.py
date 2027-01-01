"""What is different in 1.14.4: making a world goes through the screens of its own world storage."""
import sys

P = sys.modules["__main__"]


def new_world(g, name, creative=True, seed=""):
    g.click("Singleplayer")
    for step in range(12):
        g.pg.wait_for_timeout(2500)
        s = g.state()
        print("SCREEN", s["screen"], [w["text"] for w in s["widgets"]], flush=True)
        g.shot("way")
        if s["screen"] == "CreateWorldScreen":
            break
        t = [w["text"] for w in s["widgets"]]
        for want in ("Create New World", "Create New", "Singleplayer", "Continue", "Yes", "Proceed"):
            if any(want == x for x in t):
                g.click(want)
                break
    g.click("New World", "EditBox")
    g.pg.keyboard.press("Control+a")
    g.pg.keyboard.type(name, delay=20)
    if creative:
        g.click("Game Mode")
        g.click("Game Mode")
    if seed:
        g.click("More World Options")
        g.pg.wait_for_timeout(500)
        g.click("", "EditBox")
        g.pg.keyboard.type(seed, delay=20)
        g.shot("seed")
        g.click("Done")
        g.pg.wait_for_timeout(300)
    g.click("Create New World", "Button")
    P.enter(g)
