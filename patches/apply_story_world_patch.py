#!/usr/bin/env python3
"""Apply the first authored story-world upgrade to the unpacked BeyondReality project."""
from pathlib import Path
import json
import shutil
import sys


def find_one(root: Path, filename: str) -> Path:
    matches = [p for p in root.rglob(filename) if "build" not in p.parts and ".gradle" not in p.parts]
    if len(matches) != 1:
        raise SystemExit(f"Expected exactly one {filename}, found {len(matches)}: {matches}")
    return matches[0]


def main() -> None:
    if len(sys.argv) != 2:
        raise SystemExit("Usage: apply_story_world_patch.py <project-directory>")
    project = Path(sys.argv[1]).resolve()
    if not project.is_dir():
        raise SystemExit(f"Project directory does not exist: {project}")

    commands = find_one(project, "BeyondRealityCommands.java")
    source = commands.read_text(encoding="utf-8")
    import_line = "import com.beyondreality.world.StoryWorldBuilder;"
    if import_line not in source:
        anchor = "import com.beyondreality.save.StorySaveData;"
        if anchor not in source:
            raise SystemExit("Could not find import anchor in BeyondRealityCommands.java")
        source = source.replace(anchor, anchor + "\n" + import_line, 1)

    command_anchor = '.then(Commands.literal("status").executes(BeyondRealityCommands::showStatus))'
    command_line = '.then(class_2170.method_9247("start").executes(ctx -> StoryWorldBuilder.start(dispatcher, ctx)))'
    if command_line not in source:
        if command_anchor not in source:
            raise SystemExit("Could not find Mojang-mapped /br status registration anchor")
        source = source.replace(command_anchor, command_line + "\n                " + command_anchor, 1)
    commands.write_text(source, encoding="utf-8")

    builder_source = Path(__file__).with_name("StoryWorldBuilder.java")
    target = commands.parent.parent / "world" / "StoryWorldBuilder.java"
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(builder_source, target)

    mod_entrypoint = find_one(project, "BeyondRealityMod.java")
    mod_source = mod_entrypoint.read_text(encoding="utf-8")
    world_import = "import com.beyondreality.world.StoryWorldBuilder;"
    if world_import not in mod_source:
        anchor = "import com.beyondreality.world.WorldLocationRegistry;"
        if anchor not in mod_source:
            raise SystemExit("Could not find world import anchor in BeyondRealityMod.java")
        mod_source = mod_source.replace(anchor, anchor + "\n" + world_import, 1)
    registration = "        StoryWorldBuilder.registerInteractionEvents();"
    if registration not in mod_source:
        anchor = "        NpcRegistry.registerEntities();"
        if anchor not in mod_source:
            raise SystemExit("Could not find entity registration anchor in BeyondRealityMod.java")
        mod_source = mod_source.replace(anchor, anchor + "\n" + registration, 1)
    mod_entrypoint.write_text(mod_source, encoding="utf-8")

    quest_path = find_one(project, "chapter1_awakening.json")
    quest = json.loads(quest_path.read_text(encoding="utf-8"))
    objectives = quest.get("objectives", [])
    existing = {o.get("id") for o in objectives}
    anchors = [
        ("activate_anchor_1", "Активировать западный узел маяка", "signal_anchor_1"),
        ("activate_anchor_2", "Активировать восточный узел маяка", "signal_anchor_2"),
        ("activate_anchor_3", "Активировать северный узел маяка", "signal_anchor_3"),
        ("return_to_observer", "Вернуться к Наблюдателю", "beyondreality:observer"),
    ]
    for objective_id, description, target_flag in anchors:
        if objective_id not in existing:
            objectives.append({
                "id": objective_id,
                "type": "TALK_TO_NPC" if objective_id == "return_to_observer" else "TRIGGER_FLAG",
                "description": description,
                "target": target_flag,
                "requiredCount": 1,
            })
    quest["objectives"] = objectives
    quest["description"] = (
        "Поговорите с Наблюдателем, доберитесь до Края Разлома, "
        "активируйте три узла повреждённого маяка и вернитесь к нему."
    )
    quest_path.write_text(json.dumps(quest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    dialogue_path = find_one(project, "intro_stranger.json")
    dialogue = json.loads(dialogue_path.read_text(encoding="utf-8"))
    give_task = dialogue.get("nodes", {}).get("give_task")
    if give_task is not None:
        give_task["text"] = (
            "Доберись до Края Разлома, найди три узла по краю кратера "
            "и активируй каждый. Когда все три отзовутся, маяк покажет источник сигнала."
        )
        give_task["subtitle"] = (
            "Наблюдатель: «Найди три узла по краю кратера и активируй каждый. "
            "Тогда маяк покажет источник сигнала.»"
        )
    dialogue["entryNodeId"] = "entry_after_signal"
    dialogue.setdefault("nodes", {})
    dialogue["nodes"]["entry_after_signal"] = {
        "text": "Маяк ответил. Это был не случайный импульс — кто-то передал сигнал уже после закрытия «Тихого контура».",
        "subtitle": "Наблюдатель: «Кто-то передал сигнал уже после закрытия Тихого контура...»",
        "voiceSoundId": "",
        "subtitleDurationTicks": 100,
        "conditions": [{"type": "FLAG_EQUALS", "key": "beacon_reactivated", "value": "true"}],
        "fallbackNodeId": "entry_router",
        "options": [
            {
                "id": "ask_about_signal",
                "text": "Кто мог отправить этот сигнал?",
                "nextNodeId": "signal_explanation",
                "conditions": [],
                "actions": [{"type": "SET_FLAG", "key": "asked_about_signal", "value": "true"}]
            }
        ]
    }
    dialogue["nodes"]["signal_explanation"] = {
        "text": "Не знаю. Но источник находится в старой исследовательской станции. Там остались журналы эксперимента. Принеси запись с терминала — тогда мы поймём, что именно ответило.",
        "subtitle": "Наблюдатель: «Источник в старой исследовательской станции. Там остались журналы эксперимента.»",
        "voiceSoundId": "",
        "subtitleDurationTicks": 110,
        "conditions": [],
        "fallbackNodeId": "",
        "options": [
            {
                "id": "go_to_station",
                "text": "Я проверю станцию.",
                "nextNodeId": "",
                "conditions": [],
                "actions": [{"type": "SET_FLAG", "key": "station_investigation_started", "value": "true"}]
            }
        ]
    }
    dialogue_path.write_text(json.dumps(dialogue, ensure_ascii=False, indent=2) + "\\n", encoding="utf-8")


    cinematic_path = find_one(project, "chapter1_intro.json")
    cinematic = json.loads(cinematic_path.read_text(encoding="utf-8"))
    cinematic["musicSoundId"] = ""
    for step in cinematic.get("steps", []):
        step["voiceSoundId"] = ""
    cinematic_path.write_text(json.dumps(cinematic, ensure_ascii=False, indent=2) + "\\n", encoding="utf-8")

    location_path = find_one(project, "rift_edge.json")
    location = json.loads(location_path.read_text(encoding="utf-8"))
    location["ambientMusicId"] = ""
    location_path.write_text(json.dumps(location, ensure_ascii=False, indent=2) + "\\n", encoding="utf-8")

    # All dialogue remains subtitled; remove unavailable voice assets.
    for json_path in project.rglob("intro_stranger.json"):
        dialog_data = json.loads(json_path.read_text(encoding="utf-8"))
        for node in dialog_data.get("nodes", {}).values():
            node["voiceSoundId"] = ""
        json_path.write_text(json.dumps(dialog_data, ensure_ascii=False, indent=2) + "\\n", encoding="utf-8")

    print(f"Patched command registration: {commands}")
    print(f"Added story map builder: {target}")
    print(f"Registered story interactions: {mod_entrypoint}")
    print(f"Expanded Chapter 1 objectives: {quest_path}")
    print(f"Updated Observer instructions: {dialogue_path}")


if __name__ == "__main__":
    main()
