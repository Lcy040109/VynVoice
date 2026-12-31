"""Exercise the packaged HyperOS shell branches with fake settings only."""
from pathlib import Path
import subprocess
import zipfile

apk = Path(__file__).resolve().parents[1] / "dist/GVoice-Air-2.0.3.apk"
with zipfile.ZipFile(apk) as archive:
    dex = archive.read("classes.dex")
    assert archive.testzip() is None

def fragment(prefix):
    start = dex.index(prefix)
    return dex[start:dex.index(b'\0', start)].decode()

script = """
settings() { echo "$*"; }
cmd() { exit 99; }
lpt=$1
""" + fragment(b'case "$lpt"') + fragment(b'(settings --user 0 put secure long_press_timeout') + fragment(b'*) [ "$lpt"')
for value in ("", "null", "abc", "-1", "0", "149", "150", "400", "1000"):
    result = subprocess.check_output(["sh", "-c", script, "test", value], text=True)
    expected = "" if value in ("150", "400", "1000") else "--user 0 put secure long_press_timeout 400\n"
    assert result == expected, (value, result)
print("9 timeout cases passed")
