# Similar-ayah list

`similar_ayahs.py build` turns the files here into the list that ships with the app,
`src/main/resources/com/qurantutor/learning/similar_ayahs.txt`. That list holds ayah references only.
The app reads the words themselves from its own Arabic database and works out the differences on the phone.

| File | What it is |
| --- | --- |
| `curated.txt` | The list by [Waqar144](https://github.com/Waqar144/Quran_Mutashabihat_Data), from the work of Qari Idrees Al Asim and his own experience. CC0 1.0. It uses the usual surah:ayah numbers, unlike the JSON file in the same repository, which counts ayahs from 0. |
| `text_matches.txt` | Pairs that share at least 3 words in a row and 70% of their words, found by `similar_ayahs.py match`. The curated list leaves these out on purpose, such as the ayahs that repeat through Ash-Shu'ara. |
| `overrides.txt` | The reviewer's corrections, applied last. |

To correct the list, add a line to `overrides.txt` and run:

    python3 common/learning/similar-ayahs/similar_ayahs.py build

`match` and `review` need a JSON copy of the Hafs text to compare words. They use it to find pairs and never
write any of it out. The one used was `ara-quranuthmanihaf.json` from https://github.com/fawazahmed0/quran-api.
`review` lists the pairs with no two words in a row in common, for a hafiz to keep or remove.
