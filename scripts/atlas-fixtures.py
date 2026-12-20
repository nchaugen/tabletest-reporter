#!/usr/bin/env python3
"""Writes the files of chosen cases of the report format's fixtures as YAML, for the atlas.

    atlas-fixtures.py <fixture file> <out folder> <folder name>=<case name> ...

A fixture states each document as JSON, and a cell value as a value tree: a text, null,
{"list": [...]}, {"set": [...]} or {"map": [[key, value], ...]}. JSON is YAML in flow
style, so only the cell values need a change. Each case goes to a folder of its own under
the out folder: the cases share one class name, so one report cannot hold two of them.
"""
import json
import os
import sys


def tree(value):
    """A value tree of a fixture as YAML in flow style."""
    if isinstance(value, dict) and "list" in value:
        return "[" + ", ".join(map(tree, value["list"])) + "]"
    if isinstance(value, dict) and "set" in value:
        return "!!set {" + ", ".join(f"{tree(item)}: null" for item in value["set"]) + "}"
    if isinstance(value, dict) and "map" in value:
        return "{" + ", ".join(f"{tree(key)}: {tree(item)}" for key, item in value["map"]) + "}"
    return json.dumps(value)


def yaml_of(document, key=None):
    """A document of a fixture as YAML in flow style; a `value` holds a value tree."""
    if key == "value":
        return tree(document)
    if isinstance(document, dict):
        return "{" + ", ".join(f"{json.dumps(name)}: {yaml_of(item, name)}" for name, item in document.items()) + "}"
    if isinstance(document, list):
        return "[" + ", ".join(yaml_of(item, key) for item in document) + "]"
    return json.dumps(document)


def main():
    fixtures, out = sys.argv[1:3]
    wanted = dict(argument.split("=", 1) for argument in sys.argv[3:])
    with open(fixtures, encoding="utf-8") as f:
        cases = {case["name"]: case for case in json.load(f)}
    for folder, name in wanted.items():
        if name not in cases:
            sys.exit(f"{fixtures} has no case named {name!r}")
        for entry in cases[name]["input"]:
            path = os.path.join(out, folder, entry["path"])
            os.makedirs(os.path.dirname(path), exist_ok=True)
            document = next(value for key, value in entry.items() if key != "path")
            with open(path, "w", encoding="utf-8") as f:
                f.write(yaml_of(document) + "\n")


if __name__ == "__main__":
    main()
