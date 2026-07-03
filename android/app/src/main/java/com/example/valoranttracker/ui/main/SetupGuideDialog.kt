package com.example.valoranttracker.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class SetupStep(
    val number: Int,
    val title: String,
    val description: String
)

val SETUP_STEPS = listOf(
    SetupStep(
        1,
        "Open Android Settings",
        "Go to Settings > Apps on your device."
    ),
    SetupStep(
        2,
        "Find Valorant Tracker",
        "Scroll down and tap on \"Valorant Tracker\" in the app list."
    ),
    SetupStep(
        3,
        "Allow Restricted Settings",
        "Tap the three-dot menu (top-right corner of the app info screen) and select \"Allow restricted settings\"."
    ),
    SetupStep(
        4,
        "Grant Overlay Permission",
        "Go back into the app, tap \"Display over other apps\" and enable it. Then return here and tap the Pin button."
    )
)

@Composable
fun SetupGuideDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var currentStep by remember { mutableStateOf(0) }
    val step = SETUP_STEPS[currentStep]
    val isLastStep = currentStep == SETUP_STEPS.lastIndex

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF1F2326))
                .padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {

                // Header
                Text(
                    "Setup Required",
                    color = Color(0xFFFF4655),
                    fontWeight = FontWeight.Black,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Android restricts overlay permission for sideloaded apps. Follow these steps once to enable it.",
                    color = Color(0xFF8F9499),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Step progress indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SETUP_STEPS.forEachIndexed { index, _ ->
                        val isDone = index < currentStep
                        val isCurrent = index == currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    when {
                                        isDone -> Color(0xFFFF4655)
                                        isCurrent -> Color(0xFFFF4655).copy(alpha = 0.5f)
                                        else -> Color(0xFF2E3338)
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Step card
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F1214), RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Step number badge
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(Color(0xFFFF4655), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${step.number}",
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            step.title,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            step.description,
                            color = Color(0xFFBCC1C5),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep-- },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF8F9499)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E3338)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Back", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            if (isLastStep) {
                                onOpenSettings()
                                onDismiss()
                            } else {
                                currentStep++
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF4655)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            if (isLastStep) "Open Settings" else "Next",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(onClick = onDismiss) {
                    Text(
                        "Dismiss",
                        color = Color(0xFF8F9499),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
