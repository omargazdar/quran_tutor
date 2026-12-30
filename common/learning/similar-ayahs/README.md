# Similar-ayah list

`similar_ayahs.py build` turns the files here into the list that ships with the app,
`src/main/resources/com/qurantutor/learning/similar_ayahs.txt`. That list holds ayah references only.
The app reads the words themselves from its own Arabic database and works out the differences on the phone.

| File | What it is |
| --- | --- |
| `curated.txt` | The list by [Waqar144](https://github.com/Waqar144/Quran_Mutashabihat_Data), from the work of Qari Idrees Al Asim and his own experience. CC0 1.0. It uses the usual surah:ayah numbers, unlike the JSON file in the same repository, which counts ayahs from 0. |
| `text_matches.txt` | Pairs that share at least 3 words in a row and 70% of their words, found by `similar_ayahs.py match`. The curated list leaves these out on purpose, such as the ayahs that repeat through Ash-Shu'ara. |
| `compared.txt` | Pairs found by the wider comparison below, each with its reason. |
| `held_back.txt` | Pairs that share words but are unlikely to confuse anyone, each with its reason. They are left out of the app. This never removes a pair from `curated.txt`. |
| `passages.txt` | The passages that tell the same story or cover the same subject, which the wider comparison lined up. |
| `overrides.txt` | The reviewer's corrections, applied last. |

Only `curated.txt` comes from a published list. Nobody who has memorized the Quran has reviewed the other pairs yet.

The app reads one pair on each line, as `2:47-48 2:122-123`, with ` n` at the end if learners slip in the ayah after.

## The wider comparison

`match` only sees ayahs that are nearly the same as a whole. `compared.txt` was made to find the rest:

1. Every ayah was compared with every other, word by word. The same word counted fully, and another form of the
   word or another word from its root counted for less, so that small changes such as 26:16 and 20:47 are found.
   Rare words counted for more than common ones.
2. A phrase counted for less the more ayahs it is in, and for more at the start of both ayahs, because that is
   where a reciter crosses from one to the other.
3. The passages in `passages.txt` were lined up with each other in order, to find ayahs at the same point of a
   story that share fewer words. Ayahs of one surah were also compared with a lower bar.
4. Claude, an AI model, read the shared and differing words of the pairs this found and sorted them into
   `compared.txt` and `held_back.txt`. A different story alone was not a reason to hold a pair back if the wording
   is close. It was if they share only a set phrase, or if the word that differs is the subject of its surah.

The words came from the Uthmani text in https://github.com/mustafa0x/quran-morphology, which also gives the root of
each word. Its letters were checked against `ara-quranuthmanihaf.json` for every ayah.

## Changing the list

To correct the list, add a line to `overrides.txt` and run:

    python3 common/learning/similar-ayahs/similar_ayahs.py build

`match` and `review` need a JSON copy of the Hafs text to compare words. They use it to find pairs and never
write any of it out. The one used was `ara-quranuthmanihaf.json` from https://github.com/fawazahmed0/quran-api.
`review` lists the pairs with no two words in a row in common, for a hafiz to keep or remove.
