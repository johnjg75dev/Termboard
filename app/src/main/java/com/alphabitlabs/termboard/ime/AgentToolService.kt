package com.alphabitlabs.termboard.ime

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import java.io.ByteArrayOutputStream
import android.util.Base64
import com.alphabitlabs.termboard.agent.ToolCall
import com.alphabitlabs.termboard.agent.ToolDispatcher
import com.alphabitlabs.termboard.agent.ToolOutcome
import com.alphabitlabs.termboard.agent.ToolSpecs
import com.alphabitlabs.termboard.data.json.Json
import com.alphabitlabs.termboard.data.json.JsonException
import com.alphabitlabs.termboard.data.json.asObject
import com.alphabitlabs.termboard.data.json.bool
import com.alphabitlabs.termboard.data.json.int
import com.alphabitlabs.termboard.data.json.parseJson
import com.alphabitlabs.termboard.data.json.string
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.resume

/**
 * The bridge the agent uses to touch the device.
 *
 * Everything here is an [AccessibilityService] capability: reading the view tree,
 * screenshots on API 30+, and gesture dispatch for taps/swipes. The user turns it
 * on in system settings, and nothing works without it — [available] is false and
 * the engine tells the model it cannot act.
 */
class AgentToolService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AgentTools.attach(this)
        Timber.d("agent tools connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        AgentTools.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AgentTools.detach(this)
        super.onDestroy()
    }

    /* ------------------------------------------------------------- the tools */

    suspend fun runTool(call: ToolCall): ToolOutcome {
        val args = try {
            parseJson(call.arguments.ifBlank { "{}" }).asObject() ?: Json.Obj()
        } catch (error: JsonException) {
            return ToolOutcome("Bad arguments: ${error.message}", ok = false)
        }
        return try {
            when (call.name) {
                ToolSpecs.GET_SCREEN_TREE -> ToolOutcome(screenTree())
                ToolSpecs.TAKE_SCREENSHOT -> screenshot()
                ToolSpecs.TAP -> tap(args.int("x"), args.int("y"), TAP_MS)
                ToolSpecs.LONG_PRESS -> tap(args.int("x"), args.int("y"), LONG_PRESS_MS)
                ToolSpecs.SWIPE -> swipe(
                    args.int("x1"), args.int("y1"), args.int("x2"), args.int("y2"),
                    args.int("duration_ms") ?: 300,
                )
                ToolSpecs.TYPE_TEXT -> typeText(
                    args.string("text").orEmpty(),
                    args.bool("append") ?: false,
                )
                ToolSpecs.PRESS_KEY -> pressKey(args.string("key").orEmpty())
                ToolSpecs.LAUNCH_APP -> launchApp(args.string("package").orEmpty())
                else -> ToolOutcome("Unknown tool ${call.name}", ok = false)
            }
        } catch (error: Exception) {
            Timber.w(error, "tool %s failed", call.name)
            ToolOutcome("${call.name} failed: ${error.message}", ok = false)
        }
    }

    /** Indented dump of the active window: class, text, bounds, interactivity. */
    private fun screenTree(): String {
        val root = rootInActiveWindow
            ?: return "No active window. The screen may be showing a secure surface."
        val out = StringBuilder()
        out.append("package=").append(root.packageName ?: "?").append('\n')
        val rect = Rect()
        var nodes = 0

        fun walk(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || nodes >= MAX_NODES || depth > MAX_DEPTH) return
            nodes++
            val text = node.text?.toString()?.trim()
            val description = node.contentDescription?.toString()?.trim()
            val label = text?.takeIf { it.isNotEmpty() }
                ?: description?.takeIf { it.isNotEmpty() }
            var interesting = label != null || node.isClickable || node.isEditable || node.isScrollable
            // Containers with nothing to say are skipped to keep the dump small.
            if (interesting) {
                node.getBoundsInScreen(rect)
                out.append(" ".repeat(depth * 2))
                out.append(simpleClass(node.className?.toString()))
                if (node.isClickable) out.append(" clickable")
                if (node.isEditable) out.append(" editable")
                if (node.isScrollable) out.append(" scrollable")
                if (node.isCheckable) out.append(if (node.isChecked) " checked" else " unchecked")
                label?.let { out.append(" \"").append(it.take(160)).append('"') }
                out.append(" [").append(rect.left).append(',').append(rect.top)
                    .append("][").append(rect.right).append(',').append(rect.bottom).append(']')
                out.append('\n')
            }
            for (index in 0 until node.childCount) {
                walk(node.getChild(index), if (interesting) depth + 1 else depth)
            }
        }

        walk(root, 0)
        if (nodes >= MAX_NODES) out.append("… truncated at $MAX_NODES nodes\n")
        return out.toString()
    }

    private fun simpleClass(name: String?): String =
        name?.substringAfterLast('.')?.substringAfterLast('$') ?: "View"

    private suspend fun screenshot(): ToolOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return ToolOutcome("Screenshots need Android 11 or newer.", ok = false)
        }
        val bitmap = withTimeoutOrNull(5_000) { takeScreenshotBitmap() }
            ?: return ToolOutcome("The screenshot timed out.", ok = false)
        val scaled = scale(bitmap)
        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, stream)
        val base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        return ToolOutcome(
            "Screenshot ${bitmap.width}x${bitmap.height} (sent at ${scaled.width}x${scaled.height}).",
            imagePngBase64 = base64,
        )
    }

    private suspend fun takeScreenshotBitmap(): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return suspendCancellableCoroutine { continuation ->
            takeScreenshot(
                Display.DEFAULT_DISPLAY,
                mainExecutor,
                object : TakeScreenshotCallback {
                    override fun onSuccess(result: ScreenshotResult) {
                        val buffer = result.hardwareBuffer
                        val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            ?.copy(Bitmap.Config.ARGB_8888, false)
                        buffer.close()
                        continuation.resume(bitmap)
                    }

                    override fun onFailure(errorCode: Int) {
                        continuation.resume(null)
                    }
                },
            )
        }
    }

    /** Keeps screenshot payloads small enough for a token budget. */
    private fun scale(source: Bitmap): Bitmap {
        val maxWidth = 900
        if (source.width <= maxWidth) return source
        val ratio = maxWidth.toFloat() / source.width
        return Bitmap.createScaledBitmap(
            source,
            maxWidth,
            (source.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private suspend fun tap(x: Int?, y: Int?, durationMs: Long): ToolOutcome {
        if (x == null || y == null) return ToolOutcome("tap needs x and y", ok = false)
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        return dispatch(path, durationMs, "tap ($x,$y)")
    }

    private suspend fun swipe(x1: Int?, y1: Int?, x2: Int?, y2: Int?, durationMs: Int): ToolOutcome {
        if (x1 == null || y1 == null || x2 == null || y2 == null) {
            return ToolOutcome("swipe needs x1,y1,x2,y2", ok = false)
        }
        val path = Path().apply {
            moveTo(x1.toFloat(), y1.toFloat())
            lineTo(x2.toFloat(), y2.toFloat())
        }
        return dispatch(path, durationMs.coerceIn(50, 3_000).toLong(), "swipe ($x1,$y1)→($x2,$y2)")
    }

    private suspend fun dispatch(path: Path, durationMs: Long, label: String): ToolOutcome =
        withContext(Dispatchers.Main) {
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
                .build()
            val completed = suspendCancellableCoroutine { continuation ->
                val dispatched = dispatchGesture(
                    gesture,
                    object : GestureResultCallback() {
                        override fun onCompleted(gestureDescription: GestureDescription?) {
                            continuation.resume(true)
                        }

                        override fun onCancelled(gestureDescription: GestureDescription?) {
                            continuation.resume(false)
                        }
                    },
                    null,
                )
                if (!dispatched) continuation.resume(false)
            }
            if (completed) ToolOutcome("$label ok") else ToolOutcome("$label was rejected", ok = false)
        }

    private fun typeText(text: String, append: Boolean): ToolOutcome {
        val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focused == null || !focused.isEditable) {
            return ToolOutcome("No focused text field.", ok = false)
        }
        val existing = if (append) focused.text?.toString().orEmpty() else ""
        val bundle = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                existing + text,
            )
        }
        val ok = focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)
        return if (ok) {
            ToolOutcome("Typed ${text.length} characters into ${simpleClass(focused.className?.toString())}.")
        } else {
            ToolOutcome("The field rejected the text.", ok = false)
        }
    }

    private fun pressKey(key: String): ToolOutcome {
        val action = when (key.lowercase()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
            else -> -1
        }
        if (action != -1) {
            return if (performGlobalAction(action)) {
                ToolOutcome("$key pressed")
            } else {
                ToolOutcome("$key was rejected", ok = false)
            }
        }
        val focused = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return when (key.lowercase()) {
            "enter" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                focused?.performAction(
                    AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id,
                ) == true
            ) {
                ToolOutcome("enter pressed")
            } else {
                ToolOutcome("Enter is not available in this field.", ok = false)
            }
            "delete" -> {
                val text = focused?.text?.toString()
                if (focused == null || text.isNullOrEmpty()) {
                    ToolOutcome("Nothing to delete.", ok = false)
                } else {
                    val bundle = Bundle().apply {
                        putCharSequence(
                            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                            text.dropLast(1),
                        )
                    }
                    if (focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)) {
                        ToolOutcome("Deleted one character.")
                    } else {
                        ToolOutcome("The field rejected the edit.", ok = false)
                    }
                }
            }
            else -> ToolOutcome("Unsupported key '$key'.", ok = false)
        }
    }

    private fun launchApp(pkg: String): ToolOutcome {
        if (pkg.isBlank()) return ToolOutcome("launch_app needs a package", ok = false)
        val intent = packageManager.getLaunchIntentForPackage(pkg)
            ?: return ToolOutcome("No launchable activity for $pkg", ok = false)
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            startActivity(intent)
            ToolOutcome("Started $pkg")
        } catch (error: Exception) {
            ToolOutcome("Could not start $pkg: ${error.message}", ok = false)
        }
    }

    /** Short toast shown when the agent runs a tool while the panel is open. */
    @Suppress("unused")
    private fun announce(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private companion object {
        const val MAX_NODES = 400
        const val MAX_DEPTH = 40
        const val TAP_MS = 60L
        const val LONG_PRESS_MS = 700L
    }
}

/**
 * Process-wide handle so the IME (a different service in the same process) can
 * reach the accessibility service.
 */
object AgentTools : ToolDispatcher {

    @Volatile
    private var service: AgentToolService? = null

    private val connectedState = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = connectedState.asStateFlow()

    internal fun attach(service: AgentToolService) {
        this.service = service
        connectedState.value = true
    }

    internal fun detach(service: AgentToolService) {
        if (this.service === service) {
            this.service = null
            connectedState.value = false
        }
    }

    override fun available(): Boolean = service != null

    override suspend fun execute(call: ToolCall): ToolOutcome {
        val target = service
            ?: return ToolOutcome("The accessibility service is not running.", ok = false)
        return target.runTool(call)
    }
}
