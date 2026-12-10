package com.dev.epubr_eader

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.ui.component.ink.FormationArray
import com.dev.epubr_eader.ui.component.ink.InkButton
import com.dev.epubr_eader.ui.component.ink.InkPageHeader
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.component.ink.Seal
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            InkTheme {
                PaperBackground(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    FormationArray(
                        modifier = Modifier.fillMaxSize(),
                    )
                    Column(
                        modifier = Modifier.safeDrawingPadding(),
                    ) {
                        InkPageHeader(
                            title = "Tủ sách",
                            glyph = "書",
                        )
                        Text(
                            text = "Mặc Hoạ ữ ỵ — Trận Vấn Trường Sinh",
                            modifier = Modifier.padding(20.dp),
                            style = Ink.type.body,
                        )
                        Seal(
                            text = "42%",
                            modifier = Modifier.padding(20.dp),
                        )
                        InkButton(
                            text = "Thêm sách",
                            onClick = {},
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            }
        }
    }
}
