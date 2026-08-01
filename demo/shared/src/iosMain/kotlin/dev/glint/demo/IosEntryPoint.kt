package dev.glint.demo

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/**
 * Entry point for the iOS demo app.
 *
 * Called from Swift:
 * ```swift
 * struct ComposeView: UIViewControllerRepresentable {
 *     func makeUIViewController(context: Context) -> UIViewController {
 *         IosEntryPointKt.GlintViewController()
 *     }
 *     func updateUIViewController(_ vc: UIViewController, context: Context) {}
 * }
 * ```
 */
@Suppress("FunctionNaming", "unused")
fun GlintViewController(): UIViewController =
    ComposeUIViewController { GlintGallery() }
