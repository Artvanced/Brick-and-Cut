package com.artvanced.brickline.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/** A user-visible message, kept as resource id so ViewModels stay free of Context. */
data class UiMessage(@StringRes val resId: Int, val args: List<Any> = emptyList(), val id: Long = System.nanoTime())

@Composable
fun UiMessage.text(): String = stringResource(resId, *args.toTypedArray())
