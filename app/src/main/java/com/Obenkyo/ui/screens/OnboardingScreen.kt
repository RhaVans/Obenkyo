package com.Obenkyo.ui.screens

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.Obenkyo.R
import com.Obenkyo.data.model.OnboardingTrialCard
import com.Obenkyo.data.repository.ObenkyoRepository
import com.Obenkyo.ui.components.EyebrowTag
import com.Obenkyo.ui.motion.FlipCard3D
import com.Obenkyo.ui.motion.LocalMotionEnabled
import com.Obenkyo.ui.motion.ObenkyoMotion
import com.Obenkyo.ui.motion.RollingCounterText
import com.Obenkyo.ui.motion.SlidingSegmentedPill
import com.Obenkyo.ui.motion.bentoPressable
import com.Obenkyo.ui.theme.LocalHapticsEnabled
import com.Obenkyo.ui.theme.LocalJapaneseFontFamily
import com.Obenkyo.ui.theme.ObenkyoTheme
import com.Obenkyo.ui.theme.t
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlacementOption(
    val trackCode: String,
    val titleRes: Int,
    val subRes: Int,
    val icon: ImageVector
) {
    BEGINNER("HIRAGANA", R.string.ui_onb_opt_hira_title, R.string.ui_onb_opt_hira_sub, Icons.Rounded.Translate),
    KNOW_KANA("JLPT_N5", R.string.ui_onb_opt_n5_title, R.string.ui_onb_opt_n5_sub, Icons.Rounded.AutoStories),
    INTERMEDIATE("JLPT_N4", R.string.ui_onb_opt_n4_title, R.string.ui_onb_opt_n4_sub, Icons.Rounded.WorkspacePremium)
}

@Composable
fun OnboardingScreen(
    repository: ObenkyoRepository,
    onCompleted: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Steps: 1 Welcome, 2 Placement, 3 Pace, 4 3-Card Micro-Trial, 5 Micro-Win Celebration
    var step by remember { mutableIntStateOf(1) }
    var selectedTrack by remember { mutableStateOf("HIRAGANA") }
    var selectedGoal by remember { mutableIntStateOf(10) }
    var showRomaji by remember { mutableStateOf(true) }

    BackHandler(enabled = step in 2..4) {
        step -= 1
    }

    val skipOnboarding: () -> Unit = {
        scope.launch {
            repository.settings.completeOnboarding(
                startingTrack = selectedTrack,
                dailyGoal = selectedGoal,
                showRomaji = showRomaji
            )
            onCompleted()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .padding(horizontal = 24.dp, vertical = 18.dp)
    ) {
        if (step <= 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val targetProgress by animateFloatAsState(
                    targetValue = (step / 4f).coerceIn(0f, 1f),
                    animationSpec = if (motionEnabled) tween(380) else snap(),
                    label = "onboarding_step_progress"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceSubtle)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(targetProgress)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(colors.brandOrange)
                    )
                }
                Spacer(Modifier.width(14.dp))
                TextButton(onClick = skipOnboarding) {
                    Text(
                        text = t(R.string.ui_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            Spacer(Modifier.height(16.dp))
        }

        val slidePx = with(density) { 56.dp.roundToPx() }
        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (!motionEnabled) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else if (targetState >= initialState) {
                    (slideInHorizontally(tween(260)) { slidePx } + fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(260))) togetherWith
                        (slideOutHorizontally(tween(200)) { -slidePx / 2 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(240)) { -slidePx } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(180)) { slidePx / 2 } + fadeOut(tween(160)))
                }
            },
            label = "onboarding_step_transition"
        ) { currentStep ->
            when (currentStep) {
                1 -> OnboardingWelcomeStep(onGetStarted = { step = 2 })
                2 -> OnboardingPlacementStep(
                    selectedTrack = selectedTrack,
                    onSelectTrack = { selectedTrack = it },
                    onContinue = { step = 3 }
                )
                3 -> OnboardingPaceStep(
                    selectedGoal = selectedGoal,
                    onSelectGoal = { selectedGoal = it },
                    showRomaji = showRomaji,
                    onToggleRomaji = { showRomaji = it },
                    onContinue = { step = 4 }
                )
                4 -> OnboardingTrialStep(
                    startingTrack = selectedTrack,
                    repository = repository,
                    onFinishedTrial = { outcomes ->
                        scope.launch {
                            repository.recordOnboardingTrialCompletion(
                                startingTrack = selectedTrack,
                                dailyGoal = selectedGoal,
                                showRomaji = showRomaji,
                                outcomes = outcomes
                            )
                            step = 5
                        }
                    }
                )
                else -> OnboardingCelebrationStep(
                    dailyGoal = selectedGoal,
                    onGoHome = onCompleted
                )
            }
        }
    }
}

@Composable
private fun OnboardingWelcomeStep(onGetStarted: () -> Unit) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current

    Box(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "勉強",
            fontFamily = jpFont,
            fontSize = 168.sp,
            fontWeight = FontWeight.Black,
            color = colors.textPrimary.copy(alpha = if (colors.isDark) 0.08f else 0.06f),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = 28.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.padding(top = 56.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.obsidianCard,
                    border = BorderStroke(1.dp, colors.obsidianBorder)
                ) {
                    Text(
                        text = "OBENKYO",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.brandOrange,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Text(
                    text = t(R.string.ui_onb_welcome_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = t(R.string.ui_onb_welcome_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary
                )
            }

            Button(
                onClick = onGetStarted,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .bentoPressable(scaleOnPress = 0.98f, onClick = onGetStarted),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brandOrange,
                    contentColor = Color(0xFF141418)
                )
            ) {
                Text(t(R.string.ui_onb_get_started), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null)
            }
        }
    }
}

@Composable
private fun OnboardingPlacementStep(
    selectedTrack: String,
    onSelectTrack: (String) -> Unit,
    onContinue: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = t(R.string.ui_onb_place_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Text(
                text = t(R.string.ui_onb_place_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(4.dp))

            PlacementOption.entries.forEach { opt ->
                val isSelected = selectedTrack == opt.trackCode
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) colors.brandOrangeSoft else colors.surfaceCard,
                    animationSpec = tween(180),
                    label = "placement_bg"
                )
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) colors.brandOrange else colors.hairlineBorder,
                    animationSpec = tween(180),
                    label = "placement_border"
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bentoPressable(scaleOnPress = 0.975f) { onSelectTrack(opt.trackCode) },
                    shape = RoundedCornerShape(22.dp),
                    color = bgColor,
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) colors.brandOrange else colors.surfaceSubtle),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF141418) else colors.textPrimary
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = t(opt.titleRes),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = t(opt.subRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.brandOrangeInk)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.brandOrange,
                contentColor = Color(0xFF141418)
            )
        ) {
            Text(t(R.string.ui_onb_continue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OnboardingPaceStep(
    selectedGoal: Int,
    onSelectGoal: (Int) -> Unit,
    showRomaji: Boolean,
    onToggleRomaji: (Boolean) -> Unit,
    onContinue: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val paceOptions = listOf(10, 20, 40)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                text = t(R.string.ui_onb_pace_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary
            )
            Text(
                text = t(R.string.ui_onb_pace_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RollingCounterText(
                            count = selectedGoal,
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.brandOrangeInk
                        )
                    }
                    Text(
                        text = t(R.string.ui_onb_pace_items_hint, selectedGoal),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    SlidingSegmentedPill(
                        items = paceOptions,
                        selected = selectedGoal,
                        labelProvider = { goal ->
                            when (goal) {
                                10 -> t(R.string.ui_onb_pace_casual)
                                20 -> t(R.string.ui_onb_pace_steady)
                                else -> t(R.string.ui_onb_pace_focused)
                            }
                        },
                        onSelect = onSelectGoal
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.hairlineBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = t(R.string.ui_settings_romaji_hints),
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = showRomaji,
                        onCheckedChange = onToggleRomaji,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF141418),
                            checkedTrackColor = colors.brandOrange
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.brandOrange,
                contentColor = Color(0xFF141418)
            )
        ) {
            Text(t(R.string.ui_onb_continue), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OnboardingTrialStep(
    startingTrack: String,
    repository: ObenkyoRepository,
    onFinishedTrial: (List<Pair<OnboardingTrialCard, Boolean>>) -> Unit
) {
    val colors = ObenkyoTheme.colors
    val jpFont = LocalJapaneseFontFamily.current
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    var cards by remember { mutableStateOf<List<OnboardingTrialCard>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var hasTappedOnce by remember { mutableStateOf(false) }
    val outcomes = remember { mutableStateListOf<Pair<OnboardingTrialCard, Boolean>>() }
    val dragX = remember { Animatable(0f) }

    LaunchedEffect(startingTrack) {
        cards = repository.loadOnboardingTrialCards(startingTrack)
    }

    fun submitGrade(gotIt: Boolean) {
        val current = cards.getOrNull(index) ?: return
        if (hapticsEnabled) {
            view.performHapticFeedback(
                if (gotIt) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
            )
        }
        val nextOutcomes = outcomes.toList() + (current to gotIt)
        outcomes.add(current to gotIt)
        if (index + 1 >= cards.size) {
            onFinishedTrial(nextOutcomes)
        } else {
            isFlipped = false
            index += 1
        }
    }

    val currentCard = cards.getOrNull(index)
    val nextCard = cards.getOrNull(index + 1)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = t(R.string.ui_onb_trial_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (cards.isNotEmpty()) {
                    Surface(shape = CircleShape, color = colors.brandOrangeSoft) {
                        Text(
                            text = t(R.string.ui_onb_trial_progress, index + 1, cards.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.brandOrangeInk,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Text(
                text = t(R.string.ui_onb_trial_sub),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (currentCard != null) {
                if (nextCard != null) {
                    val peekFraction = (abs(dragX.value) / 260f).coerceIn(0f, 1f)
                    val backScale = 0.94f + 0.06f * peekFraction
                    val backAlpha = 0.65f + 0.35f * peekFraction
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(276.dp)
                            .graphicsLayer {
                                scaleX = backScale
                                scaleY = backScale
                                translationY = 14f * density
                                alpha = backAlpha
                            },
                        shape = RoundedCornerShape(26.dp),
                        color = colors.surfaceSubtle,
                        border = BorderStroke(1.dp, colors.hairlineBorder)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = nextCard.displaySymbol,
                                fontFamily = jpFont,
                                fontSize = if (nextCard.displaySymbol.length <= 2) 64.sp else 36.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                val dragFraction = (dragX.value / 170f).coerceIn(-1f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(276.dp)
                        .offset { IntOffset(dragX.value.roundToInt(), 0) }
                        .graphicsLayer {
                            if (motionEnabled) {
                                rotationZ = dragFraction * 11f
                            }
                        }
                        .pointerInput(index) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    scope.launch {
                                        when {
                                            dragX.value > 150f -> {
                                                dragX.animateTo(720f, tween(160))
                                                dragX.snapTo(0f)
                                                submitGrade(true)
                                            }
                                            dragX.value < -150f -> {
                                                dragX.animateTo(-720f, tween(160))
                                                dragX.snapTo(0f)
                                                submitGrade(false)
                                            }
                                            else -> dragX.animateTo(0f, ObenkyoMotion.SpatialSpring)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch { dragX.animateTo(0f, ObenkyoMotion.SpatialSpring) }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    scope.launch { dragX.snapTo(dragX.value + dragAmount) }
                                }
                            )
                        }
                ) {
                    FlipCard3D(
                        isFlipped = isFlipped,
                        onFlip = {
                            hasTappedOnce = true
                            isFlipped = !isFlipped
                        },
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(26.dp),
                        containerColor = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.hairlineBorder),
                        front = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(22.dp)
                            ) {
                                EyebrowTag(
                                    text = currentCard.metaLabel,
                                    color = colors.brandOrangeInk,
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                                Text(
                                    text = currentCard.displaySymbol,
                                    fontFamily = jpFont,
                                    fontSize = if (currentCard.displaySymbol.length <= 2) 72.sp else 40.sp,
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !hasTappedOnce,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                ) {
                                    Text(
                                        text = t(R.string.ui_onb_trial_flip_prompt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        },
                        back = {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(22.dp)
                            ) {
                                EyebrowTag(
                                    text = currentCard.metaLabel,
                                    color = colors.brandOrangeInk,
                                    modifier = Modifier.align(Alignment.TopStart)
                                )
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = currentCard.displaySymbol,
                                        fontFamily = jpFont,
                                        fontSize = 36.sp,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = currentCard.answerTitle,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = currentCard.readingHint,
                                        fontFamily = jpFont,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.brandOrangeInk,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { submitGrade(false) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.semanticErrorInk)
            ) {
                Icon(Icons.Rounded.Replay, contentDescription = null, tint = colors.semanticErrorInk)
                Spacer(Modifier.width(4.dp))
                Text(t(R.string.ui_deck_again), color = colors.semanticErrorInk, maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    hasTappedOnce = true
                    isFlipped = !isFlipped
                },
                modifier = Modifier.height(48.dp),
                shape = CircleShape
            ) {
                Icon(Icons.Rounded.FlipCameraAndroid, contentDescription = t(R.string.ui_onb_trial_flip_btn), tint = colors.textPrimary)
            }
            Button(
                onClick = { submitGrade(true) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.brandOrange,
                    contentColor = Color(0xFF141418)
                )
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(t(R.string.ui_deck_got_it), fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun OnboardingCelebrationStep(
    dailyGoal: Int,
    onGoHome: () -> Unit
) {
    val colors = ObenkyoTheme.colors
    val motionEnabled = LocalMotionEnabled.current
    val hapticsEnabled = LocalHapticsEnabled.current
    val view = LocalView.current

    val progressAnim = remember { Animatable(0f) }
    var shownScore by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
        shownScore = 3
        if (motionEnabled) {
            progressAnim.animateTo(1f, tween(520))
        } else {
            progressAnim.snapTo(1f)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(12.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val ringColor = colors.brandOrange
            val checkColor = colors.brandOrangeInk
            Canvas(modifier = Modifier.size(104.dp)) {
                val strokePx = 6.dp.toPx()
                val ringProgress = (progressAnim.value * 1.4f).coerceIn(0f, 1f)
                val checkProgress = ((progressAnim.value - 0.35f) / 0.65f).coerceIn(0f, 1f)

                drawArc(
                    color = ringColor.copy(alpha = 0.2f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(size.width - strokePx, size.height - strokePx)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * ringProgress,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    topLeft = Offset(strokePx / 2, strokePx / 2),
                    size = Size(size.width - strokePx, size.height - strokePx)
                )
                if (checkProgress > 0f) {
                    val checkPath = Path().apply {
                        moveTo(size.width * 0.28f, size.height * 0.52f)
                        lineTo(size.width * 0.44f, size.height * 0.68f)
                        lineTo(size.width * 0.72f, size.height * 0.34f)
                    }
                    val partial = Path()
                    val pm = PathMeasure()
                    pm.setPath(checkPath, false)
                    pm.getSegment(0f, pm.length * checkProgress, partial, true)
                    drawPath(
                        path = partial,
                        color = checkColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            Surface(shape = CircleShape, color = colors.brandOrangeSoft) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    RollingCounterText(
                        count = shownScore,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.brandOrangeInk
                    )
                    Text(
                        text = "/3",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.brandOrangeInk
                    )
                }
            }

            Text(
                text = t(R.string.ui_onb_win_title),
                style = MaterialTheme.typography.headlineLarge,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = t(R.string.ui_onb_win_sub, 3, dailyGoal),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick = onGoHome,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.brandOrange,
                contentColor = Color(0xFF141418)
            )
        ) {
            Text(t(R.string.ui_onb_win_cta), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
