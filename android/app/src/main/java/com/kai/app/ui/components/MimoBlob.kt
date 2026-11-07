package com.kai.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Path

/** Builds the Mimo organic blob path scaled so 108 viewport units = [scale] px. */
fun buildMimoBlobPath(scale: Float): Path {
    val blob = Path()
    blob.moveTo(77.0F * scale, 54.0F * scale)
    blob.cubicTo(77.0F * scale, 55.2F * scale, 76.0F * scale, 56.5F * scale, 74.9F * scale, 57.5F * scale)
    blob.cubicTo(73.9F * scale, 58.4F * scale, 72.2F * scale, 59.2F * scale, 70.9F * scale, 59.8F * scale)
    blob.cubicTo(69.6F * scale, 60.4F * scale, 68.1F * scale, 60.7F * scale, 67.0F * scale, 61.0F * scale)
    blob.cubicTo(65.8F * scale, 61.4F * scale, 64.8F * scale, 61.5F * scale, 64.0F * scale, 61.9F * scale)
    blob.cubicTo(63.2F * scale, 62.2F * scale, 62.6F * scale, 62.5F * scale, 62.2F * scale, 63.1F * scale)
    blob.cubicTo(61.7F * scale, 63.8F * scale, 61.6F * scale, 64.6F * scale, 61.2F * scale, 65.8F * scale)
    blob.cubicTo(60.9F * scale, 66.9F * scale, 60.8F * scale, 68.7F * scale, 60.2F * scale, 70.1F * scale)
    blob.cubicTo(59.6F * scale, 71.5F * scale, 58.8F * scale, 73.3F * scale, 57.8F * scale, 74.2F * scale)
    blob.cubicTo(56.8F * scale, 75.1F * scale, 55.2F * scale, 75.7F * scale, 54.0F * scale, 75.7F * scale)
    blob.cubicTo(52.8F * scale, 75.6F * scale, 51.3F * scale, 74.6F * scale, 50.3F * scale, 73.7F * scale)
    blob.cubicTo(49.3F * scale, 72.7F * scale, 48.5F * scale, 71.1F * scale, 47.9F * scale, 69.9F * scale)
    blob.cubicTo(47.2F * scale, 68.6F * scale, 46.9F * scale, 67.3F * scale, 46.5F * scale, 66.2F * scale)
    blob.cubicTo(46.1F * scale, 65.1F * scale, 46.0F * scale, 64.2F * scale, 45.6F * scale, 63.4F * scale)
    blob.cubicTo(45.2F * scale, 62.7F * scale, 45.0F * scale, 62.1F * scale, 44.3F * scale, 61.7F * scale)
    blob.cubicTo(43.6F * scale, 61.2F * scale, 42.7F * scale, 61.1F * scale, 41.5F * scale, 60.8F * scale)
    blob.cubicTo(40.2F * scale, 60.5F * scale, 38.4F * scale, 60.4F * scale, 36.9F * scale, 59.8F * scale)
    blob.cubicTo(35.4F * scale, 59.3F * scale, 33.5F * scale, 58.5F * scale, 32.5F * scale, 57.6F * scale)
    blob.cubicTo(31.5F * scale, 56.6F * scale, 30.9F * scale, 55.2F * scale, 31.0F * scale, 54.0F * scale)
    blob.cubicTo(31.0F * scale, 52.8F * scale, 32.0F * scale, 51.5F * scale, 33.1F * scale, 50.5F * scale)
    blob.cubicTo(34.1F * scale, 49.6F * scale, 35.8F * scale, 48.8F * scale, 37.1F * scale, 48.2F * scale)
    blob.cubicTo(38.4F * scale, 47.6F * scale, 39.9F * scale, 47.3F * scale, 41.0F * scale, 47.0F * scale)
    blob.cubicTo(42.2F * scale, 46.6F * scale, 43.2F * scale, 46.5F * scale, 44.0F * scale, 46.1F * scale)
    blob.cubicTo(44.8F * scale, 45.8F * scale, 45.4F * scale, 45.5F * scale, 45.8F * scale, 44.9F * scale)
    blob.cubicTo(46.3F * scale, 44.2F * scale, 46.4F * scale, 43.4F * scale, 46.8F * scale, 42.2F * scale)
    blob.cubicTo(47.1F * scale, 41.1F * scale, 47.2F * scale, 39.3F * scale, 47.8F * scale, 37.9F * scale)
    blob.cubicTo(48.4F * scale, 36.5F * scale, 49.2F * scale, 34.7F * scale, 50.2F * scale, 33.8F * scale)
    blob.cubicTo(51.2F * scale, 32.9F * scale, 52.8F * scale, 32.3F * scale, 54.0F * scale, 32.3F * scale)
    blob.cubicTo(55.2F * scale, 32.4F * scale, 56.7F * scale, 33.4F * scale, 57.7F * scale, 34.3F * scale)
    blob.cubicTo(58.7F * scale, 35.3F * scale, 59.5F * scale, 36.9F * scale, 60.1F * scale, 38.1F * scale)
    blob.cubicTo(60.8F * scale, 39.4F * scale, 61.1F * scale, 40.7F * scale, 61.5F * scale, 41.8F * scale)
    blob.cubicTo(61.9F * scale, 42.9F * scale, 62.0F * scale, 43.8F * scale, 62.4F * scale, 44.6F * scale)
    blob.cubicTo(62.8F * scale, 45.3F * scale, 63.0F * scale, 45.9F * scale, 63.7F * scale, 46.3F * scale)
    blob.cubicTo(64.4F * scale, 46.8F * scale, 65.3F * scale, 46.9F * scale, 66.5F * scale, 47.2F * scale)
    blob.cubicTo(67.8F * scale, 47.5F * scale, 69.6F * scale, 47.6F * scale, 71.1F * scale, 48.2F * scale)
    blob.cubicTo(72.6F * scale, 48.7F * scale, 74.5F * scale, 49.5F * scale, 75.5F * scale, 50.4F * scale)
    blob.cubicTo(76.5F * scale, 51.4F * scale, 77.1F * scale, 52.8F * scale, 77.0F * scale, 54.0F * scale)
    blob.close()
    return blob
}

@Composable
fun rememberMimoBlobPath(scale: Float): Path = remember(scale) { buildMimoBlobPath(scale) }