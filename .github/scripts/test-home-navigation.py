"""Check the launcher bottom bar and the Updates list on an Android device."""

import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, timeout=30)


def launcher_component(package):
    result = adb("shell", "cmd", "package", "query-activities", "--components",
                 "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER",
                 "-p", package)
    components = [line.strip() for line in result.splitlines()
                  if line.strip().startswith(package + "/")]
    if package == "com.dado.openstore.debug":
        components = [c for c in components
                      if c.split("/", 1)[1] != "leakcanary.internal.activity.LeakLauncherActivity"]
    if len(components) != 1:
        raise SystemExit(f"Expected one OpenStore launcher, found {components!r}.")
    return components[0]


def bounds(node):
    return tuple(map(int, re.findall(r"-?\d+", node.get("bounds", ""))))


def visible_nodes(root, package):
    for node in root.iter("node"):
        if node.get("package") == package:
            left, top, right, bottom = bounds(node)
            if right > left and bottom > top:
                yield node


def updates_button(root, package):
    nodes = list(visible_nodes(root, package))
    ready = any(node.get("text") in ("No available apps", "Nessuna app disponibile")
                or node.get("resource-id") == f"{package}:id/search_fab" for node in nodes)
    if not ready:
        return None
    screen_bottom = max(bounds(node)[3] for node in nodes)
    buttons = {}
    for node in nodes:
        left, top, right, bottom = bounds(node)
        if top < screen_bottom * 0.65:
            continue
        for label, resource, italian in (("Explore", "available", "Esplora"),
                                         ("Installed", "installed", "Installato"),
                                         ("Updates", "updates", "Aggiornamenti")):
            labels = (node.get("text"), node.get("content-desc"))
            if node.get("resource-id") == f"{package}:string/{resource}" or label in labels or italian in labels:
                buttons[label] = (left, top, right, bottom)
    if len(buttons) == 3:
        explore, installed, updates = (buttons[k] for k in ("Explore", "Installed", "Updates"))
        same_row = max(box[1] for box in buttons.values()) < min(box[3] for box in buttons.values())
        if same_row and explore[2] <= installed[0] and installed[2] <= updates[0]:
            return (updates[0] + updates[2]) // 2, (updates[1] + updates[3]) // 2
    return None


def wait_for(check, message):
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        dump = adb("shell", "f=/data/local/tmp/openstore-home.xml; : > $f && "
                   "uiautomator dump $f >/dev/null && cat $f")
        start = dump.find("<hierarchy")
        end = dump.find("</hierarchy>")
        if start >= 0 and end >= start:
            result = check(ET.fromstring(dump[start:end + len("</hierarchy>")]))
            if result:
                return result
        time.sleep(1)
    raise SystemExit(message)


def main(package):
    adb("shell", "am", "start", "-S", "-W", "-a", "android.intent.action.MAIN",
        "-c", "android.intent.category.LAUNCHER", "-n", launcher_component(package))
    x, y = wait_for(lambda root: updates_button(root, package),
                    "Expected the search button and the three launcher tabs at the bottom.")
    adb("shell", "input", "tap", str(x), str(y))

    def shows_updates(root):
        return any(node.get("text") in ("All your apps are up-to-date", "Tutte le app sono aggiornate")
                   or node.get("resource-id") == f"{package}:id/update_all"
                   for node in visible_nodes(root, package))

    wait_for(shows_updates, "Tapping Updates did not display the Updates list.")
    print("Launcher bottom bar and Updates list verified.")


if __name__ == "__main__":
    main(sys.argv[1])
