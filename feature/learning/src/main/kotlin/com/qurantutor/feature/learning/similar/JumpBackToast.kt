package com.qurantutor.feature.learning.similar

import android.content.Context
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.quran.labs.androidquran.common.ui.core.QuranIcons
import com.quran.labs.androidquran.common.ui.core.QuranTheme
import com.qurantutor.feature.learning.R

/** Offers the way back after going to a similar ayah. [from] names the ayah the learner came from. */
fun createJumpBackToast(context: Context, from: String, onBack: () -> Unit, onDismiss: () -> Unit): ComposeView =
  ComposeView(context).apply {
    setContent {
      QuranTheme {
        JumpBackToast(from, onBack, onDismiss)
      }
    }
  }

@Composable
internal fun JumpBackToast(from: String, onBack: () -> Unit, onDismiss: () -> Unit) {
  Surface(
    color = MaterialTheme.colorScheme.inverseSurface,
    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
    shape = RoundedCornerShape(13.dp),
    modifier = Modifier.fillMaxWidth().padding(14.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      TextButton(onClick = onBack, modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.learning_similar_back_to, from),
          color = MaterialTheme.colorScheme.inverseOnSurface
        )
      }
      IconButton(onClick = onDismiss) {
        Icon(QuranIcons.Close, contentDescription = stringResource(R.string.learning_similar_dismiss))
      }
    }
  }
}
