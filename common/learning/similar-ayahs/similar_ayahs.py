#!/usr/bin/env python3
"""Builds the similar-ayah list that ships with the app. See README.md in this folder.

The output holds ayah references only. Quran text is read (by `match`) to find similar
ayahs, but it is never written to any file.
"""
import argparse
import collections
import csv
import difflib
import json
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
CURATED = HERE / "curated.txt"
TEXT_MATCHES = HERE / "text_matches.txt"
COMPARED = HERE / "compared.txt"
HELD_BACK = HERE / "held_back.txt"
PASSAGES = HERE / "passages.txt"
REFRAINS = HERE / "refrains.txt"
OVERRIDES = HERE / "overrides.txt"
OUTPUT = HERE.parent / "src/main/resources/com/qurantutor/learning/similar_ayahs.txt"

AYAH_COUNTS = [
    7, 286, 200, 176, 120, 165, 206, 75, 129, 109, 123, 111, 43, 52, 99, 128, 111, 110, 98, 135,
    112, 78, 118, 64, 77, 227, 93, 88, 69, 60, 34, 30, 73, 54, 45, 83, 182, 88, 75, 85, 54, 53, 89,
    59, 37, 35, 38, 29, 18, 45, 60, 49, 62, 55, 78, 96, 29, 22, 24, 13, 14, 11, 11, 18, 12, 12, 30,
    52, 52, 44, 28, 28, 20, 56, 40, 31, 50, 40, 46, 42, 29, 19, 36, 25, 22, 17, 19, 26, 30, 20, 15,
    21, 11, 8, 8, 19, 5, 8, 8, 11, 11, 8, 3, 9, 5, 4, 7, 3, 6, 3, 5, 4, 5, 6,
]

# How alike two ayahs must be for `match`: words in a row, and the share of words in common.
MIN_RUN = 3
MIN_SHARE = 0.7

# Marks that show where to pause or how one word runs into the next, and don't make it another word.
IGNORED = re.compile("[\u0640\u0652\u0653\u06d6-\u06dc\u06de-\u06e2\u06e4\u06e9\u06ed\u200f]")
OPEN_TANWEEN = str.maketrans("\u08f0\u08f1\u08f2\u0657\u065e\u0656", "\u064b\u064c\u064d\u064b\u064c\u064d")


def parse_span(text):
    """Reads 2:47, 2:47-48 or 2:47,2:48 as (sura, first ayah, last ayah)."""
    if "," in text:
        ayahs = [tuple(map(int, part.split(":"))) for part in text.split(",") if part]
        sura, first = ayahs[0]
        if ayahs != [(sura, first + i) for i in range(len(ayahs))]:
            sys.exit(f"Not consecutive ayahs: {text}")
        span = (sura, first, first + len(ayahs) - 1)
    else:
        sura, ayahs = text.split(":")
        first, _, last = ayahs.partition("-")
        span = (int(sura), int(first), int(last or first))
    sura, first, last = span
    if not (1 <= sura <= 114 and 1 <= first <= last <= AYAH_COUNTS[sura - 1]):
        sys.exit(f"No such ayah: {text}")
    return span


def show(span):
    sura, first, last = span
    return f"{sura}:{first}" if first == last else f"{sura}:{first}-{last}"


def lines(path):
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.split("#")[0].strip()
        if line:
            yield line


def read_curated():
    """Returns {(span, span): whether what follows matters}, in the list author's own format."""
    pairs = {}
    for line in lines(CURATED):
        body, _, context = line.partition("\\")
        # one line has a second "|" where the others have a comma
        source, *targets = body.split("|")
        targets = ",".join(targets)
        # "/" separates groups of ayahs, and "," separates single ones when there is no "/"
        targets = targets.split("/") if "/" in targets else targets.split(",")
        for target in filter(None, targets):
            pair = tuple(sorted((parse_span(source), parse_span(target))))
            pairs[pair] = pairs.get(pair, False) or context == "n"
    return pairs


def read_pairs(path):
    """Returns {(span, span): whether what follows matters} from lines such as "2:63 2:93 n"."""
    pairs = {}
    for line in lines(path):
        first, second, *follows = line.split()
        if follows not in ([], ["n"]):
            sys.exit(f"Expected two references and maybe n: {line}")
        pairs[tuple(sorted((parse_span(first), parse_span(second))))] = follows == ["n"]
    return pairs


def check_passages():
    for line in lines(PASSAGES):
        name, _, spans = line.partition("|")
        if len([parse_span(span) for span in spans.split()]) < 2:
            sys.exit(f"Nothing to compare: {name}")


def covered(pairs):
    """Every pair of single ayahs that the given pairs already put side by side."""
    return {
        tuple(sorted(((a[0], x), (b[0], y))))
        for a, b in pairs
        for x in range(a[1], a[2] + 1)
        for y in range(b[1], b[2] + 1)
    }


def read_refrains():
    """Returns {ayah: every ayah of the same refrain}."""
    refrains = [tuple(parse_span(ref)[:2] for ref in line.split()) for line in lines(REFRAINS)]
    return {ayah: refrain for refrain in refrains for ayah in refrain}


def without_refrains(pairs, already):
    """
    Drops the pairs within a refrain, because it is the same everywhere and nothing tells its places apart.
    An ayah that only resembles a refrain is paired once, with the nearest place in the same surah or else the first.
    """
    refrains = read_refrains()
    kept = {}
    best = {}
    for (a, b), follows in pairs.items():
        first, second = refrains.get(a[:2]), refrains.get(b[:2])
        if first and first == second:
            continue
        if not first and not second:
            kept[a, b] = follows
            continue
        refrain, ayah, other = (first, a, b) if first else (second, b, a)
        if any(tuple(sorted((place, other[:2]))) in already for place in refrain):
            continue
        distance = abs(ayah[1] - other[1]) if ayah[0] == other[0] else ayah[1]
        key = refrain, second or other[:2]
        if key not in best or distance < best[key][0]:
            best[key] = distance, (a, b), follows
    kept.update({pair: follows for _, pair, follows in best.values()})
    return kept


def read_candidates():
    """Returns the generated pairs that wait for a reviewer. None of them is in the app unless overrides.txt adds it."""
    already = covered(read_curated())
    held_back = read_pairs(HELD_BACK)
    compared = read_pairs(COMPARED)
    if both := held_back.keys() & compared.keys():
        sys.exit(f"Both kept and held back: {sorted(both)}")
    # compared.txt comes second, because it also says when to show what follows
    generated = {
        (a, b): follows
        for (a, b), follows in [*read_pairs(TEXT_MATCHES).items(), *compared.items()]
        if (a[:2], b[:2]) not in already and (a, b) not in held_back
    }
    return without_refrains(generated, already)


def build():
    pairs = read_curated()
    for line in lines(OVERRIDES):
        change, *spans = line.split()
        pair = tuple(sorted(map(parse_span, spans[:2])))
        if change == "+":
            pairs[pair] = spans[2:] == ["n"]
        elif change == "-":
            if pair not in pairs:
                sys.exit(f"Can't remove a pair that isn't there: {line}")
            del pairs[pair]
        else:
            sys.exit(f"Start the line with + or -: {line}")
    return pairs


def rows(pairs):
    return [f"{show(a)} {show(b)}" + (" n" if follows else "") for (a, b), follows in sorted(pairs.items())]


def write_candidates():
    """Prints the pairs to review, written as overrides.txt takes them."""
    in_app = build()
    for row in rows({pair: follows for pair, follows in read_candidates().items() if pair not in in_app}):
        print("+", row)


def write_build():
    check_passages()
    read_candidates()
    pairs = build()
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text("\n".join(rows(pairs)) + "\n", encoding="utf-8")
    ayahs = {(s, a) for pair in pairs for s, first, last in pair for a in range(first, last + 1)}
    print(f"{len(pairs)} pairs covering {len(ayahs)} ayahs")


def word_key(word):
    key = IGNORED.sub("", word).translate(OPEN_TANWEEN)
    key = re.sub("^(.)([\u064b-\u0650]?)\u0651", r"\1\2", key)
    return key.rstrip("\u06e5\u06e6")


def read_words(path):
    """Reads {"quran": [{"chapter", "verse", "text"}]} as {(sura, ayah): words}."""
    verses = json.loads(pathlib.Path(path).read_text(encoding="utf-8"))["quran"]
    words = {(v["chapter"], v["verse"]): [k for k in map(word_key, v["text"].split()) if k] for v in verses}
    if {s: sum(1 for x in words if x[0] == s) for s in range(1, 115)} != dict(enumerate(AYAH_COUNTS, 1)):
        sys.exit("The text doesn't have the 6,236 ayahs of the Madani mushaf")
    return words


def matching_blocks(first, second):
    return difflib.SequenceMatcher(None, first, second, False).get_matching_blocks()[:-1]


def match(text_path):
    words = read_words(text_path)
    phrases = collections.defaultdict(set)
    for ayah, ayah_words in words.items():
        for i in range(len(ayah_words) - MIN_RUN + 1):
            phrases[tuple(ayah_words[i:i + MIN_RUN])].add(ayah)
    candidates = {(a, b) for ayahs in phrases.values() for a in ayahs for b in ayahs if a < b}
    found = []
    for a, b in sorted(candidates):
        same = sum(block.size for block in matching_blocks(words[a], words[b]))
        if 2 * same >= MIN_SHARE * (len(words[a]) + len(words[b])):
            found.append(f"{a[0]}:{a[1]} {b[0]}:{b[1]}")
    header = "# Generated by `similar_ayahs.py match`. Don't edit; use overrides.txt.\n"
    TEXT_MATCHES.write_text(header + "\n".join(found) + "\n", encoding="utf-8")
    print(f"{len(found)} pairs share at least {MIN_SHARE:.0%} of their words")


def review(text_path, output):
    """Lists the pairs with no two words in a row in common, for a hafiz to keep or remove."""
    words = read_words(text_path)

    def span_words(span):
        return [w for ayah in range(span[1], span[2] + 1) for w in words[span[0], ayah]]

    def link(span):
        return "https://quran.com/" + show(span).replace(":", "/")

    loose = [
        pair for pair in sorted(build())
        if max((block.size for block in matching_blocks(*map(span_words, pair))), default=0) < 2
    ]
    with open(output, "w", newline="", encoding="utf-8-sig") as file:
        writer = csv.writer(file)
        writer.writerow(["First", "Second", "First link", "Second link", "Keep or remove", "Notes"])
        writer.writerows([show(a), show(b), link(a), link(b), "", ""] for a, b in loose)
    print(f"{len(loose)} pairs to review")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("build")
    commands.add_parser("candidates")
    commands.add_parser("match").add_argument("text")
    review_parser = commands.add_parser("review")
    review_parser.add_argument("text")
    review_parser.add_argument("output")
    args = parser.parse_args()
    if args.command == "build":
        write_build()
    elif args.command == "candidates":
        write_candidates()
    elif args.command == "match":
        match(args.text)
    else:
        review(args.text, args.output)
