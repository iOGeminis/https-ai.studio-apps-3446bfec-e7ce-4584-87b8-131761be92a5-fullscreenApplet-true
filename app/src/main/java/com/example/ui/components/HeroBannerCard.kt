package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldVerified

@Composable
fun HeroBannerCard(
  port: Int,
  isE2bKeyConfigured: Boolean,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 4.dp,
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(172.dp)
          .clip(MaterialTheme.shapes.large)
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_sandbox_hero_1797178090034),
        contentDescription = "Encrypted HTTPS sandbox cube illustration",
        modifier = Modifier.fillMaxSize(),
        contentScale = ContentScale.Crop,
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    Color(0xEE080D18),
                    Color(0xCC0C1526),
                    Color(0x550C1526),
                  )
              )
            )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            color = Color(0xCC0D2926),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, EmeraldVerified.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = EmeraldVerified,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "TLS :$port",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFD1FAE5),
              )
            }
          }

          Surface(
            color = Color(0xCC111827),
            shape = RoundedCornerShape(50),
            border =
              BorderStroke(
                1.dp,
                if (isE2bKeyConfigured) EmeraldVerified.copy(alpha = 0.5f)
                else AmberWarning.copy(alpha = 0.5f),
              ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (isE2bKeyConfigured) EmeraldVerified else AmberWarning)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Outlined.Key,
                contentDescription = null,
                tint = if (isE2bKeyConfigured) EmeraldVerified else AmberWarning,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = if (isE2bKeyConfigured) "E2B Key Ready" else "Key Pending",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFF8FAFC),
              )
            }
          }
        }

        Column {
          Text(
            text = stringResource(R.string.hero_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFF8FAFC),
            fontWeight = FontWeight.Bold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.hero_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFCBD5E1),
            maxLines = 2,
          )
        }
      }
    }
  }
}
