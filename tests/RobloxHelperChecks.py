"""Replay synthetic events without starting ADB."""
from pathlib import Path
source = (Path(__file__).resolve().parents[1] / "tools/MireuRobloxLive.sh").read_text()
scope = {}
exec(source.split("<<'PY'\n", 1)[1].split("try:run()", 1)[0], scope)
update = scope["update"]
seen = {}
a = update(["100 placeId=12", "101 universeId=34"], seen, None, 102)
assert a == ("12", "34")
assert update(["103 random"], seen, a, 104) == a
assert update(["104 onGameLeft placeId=12 universeId=34"], seen, a, 105) is None
assert update(["104 placeId=12", "115 universeId=34"], seen, None, 116) is None
assert update(["117 leaveGame", "118 placeId=15 universeId=37"], seen, a, 119) == ("15", "37")
assert update(["120 placeId=12", "121 game shutdown complete", "122 universeId=34"], seen, a, 123) is None
assert update(["124 placeId=12 universeId=34"], {}, None, 140) is None
print("Roblox helper checks passed")
