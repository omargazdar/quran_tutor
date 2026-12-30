package com.qurantutor.feature.learning.mistakes

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.qurantutor.feature.learning.R

fun createMistakeMarkedToast(context: Context, onUndo: () -> Unit): ComposeView =
  ComposeView(context).apply {
    setContent {
      QuranTheme {
        Surface(
          color = MaterialTheme.colorScheme.inverseSurface,
          contentColor = MaterialTheme.colorScheme.inverseOnSurface,
          shape = RoundedCornerShape(13.dp),
          modifier = Modifier.fillMaxWidth().padding(14.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
            Text(stringResource(R.string.learning_mistake_marked), modifier = Modifier.weight(1f))
            TextButton(onClick = onUndo) {
              Text(stringResource(R.string.learning_mistake_undo), color = MaterialTheme.colorScheme.inversePrimary)
            }
          }
        }
      }
    }
  }
