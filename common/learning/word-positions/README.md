# Where each word is on the page

`word_positions.txt` in this module's resources says where every word is on the line-by-line Madani pages. The page
files that the app downloads only have the positions of whole ayahs, and marking one word needs more than that.

Each line is for one ayah on one line of a page: the page, the line counting from 0, the ayah, and the left and right
edge of each word in reading order. Edges are in pixels of a page 1440 wide. There is no Quran text in the file.

## How they were measured

1. The page and line of each word come from the page data of
   [quran-qcf4](https://www.npmjs.com/package/quran-qcf4) 1.1.0 (MIT license,
   copyright 2026 Mohamad Hajj Rabee), which describes the same 1441 print.
2. The shape of each word, drawn with that print's font, was looked for in the app's own page images near the place
   where the font would put it. The place where it fits best is its position. The font itself isn't in this repository.
3. Two long tails that run back under the words before them, on pages 289 and 313, were cut short.

## What was checked

- The words are the same as those of the app's Arabic text, letter by letter and in number, in all 6,236 ayahs. Five
  words that the print sets as two were joined, and the sign for a prostration isn't counted as a word.
- All but 48 of the 77,428 words fit the images almost exactly (a score of 0.9 or more out of 1). The rest are set a
  little differently in the images, and their positions are the best fit between their neighbours.
- Every word lies inside its own ayah's area in the page files.

`BundledWordPositionsTest` checks that no word is missing or out of order.
