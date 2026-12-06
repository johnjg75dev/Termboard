package com.alphabitlabs.termboard.agent

import com.alphabitlabs.termboard.data.json.Json

/**
 * The tools the model may call.
 *
 * Coordinates are pixels in the current screen, exactly as reported by
 * `get_screen_tree`, so a model never has to guess a scale factor. Screenshots
 * are only offered when the user enabled the vision option.
 */
object ToolSpecs {

    const val GET_SCREEN_TREE = "get_screen_tree"
    const val TAKE_SCREENSHOT = "take_screenshot"
    const val TAP = "tap"
    const val LONG_PRESS = "long_press"
    const val SWIPE = "swipe"
    const val TYPE_TEXT = "type_text"
    const val PRESS_KEY = "press_key"
    const val LAUNCH_APP = "launch_app"

    val getScreenTree = ToolSpec(
        name = GET_SCREEN_TREE,
        description = "Read the accessibility tree of the current screen as indented text: " +
            "each line has the view class, any text, its bounds [left,top][right,bottom] " +
            "(screen pixels) and whether it is clickable/editable. Use this before acting.",
        parameters = schema(emptyList()),
    )

    val takeScreenshot = ToolSpec(
        name = TAKE_SCREENSHOT,
        description = "Capture the screen and attach it as an image (vision models only). " +
            "Use it when the tree is not enough, e.g. to read a chart or an image.",
        parameters = schema(emptyList()),
    )

    val tap = ToolSpec(
        name = TAP,
        description = "Tap a point on the screen.",
        parameters = schema(
            listOf("x" to number("Horizontal pixel coordinate"), "y" to number("Vertical pixel coordinate")),
            required = listOf("x", "y"),
        ),
    )

    val longPress = ToolSpec(
        name = LONG_PRESS,
        description = "Press and hold a point on the screen (opens context menus).",
        parameters = schema(
            listOf("x" to number("Horizontal pixel coordinate"), "y" to number("Vertical pixel coordinate")),
            required = listOf("x", "y"),
        ),
    )

    val swipe = ToolSpec(
        name = SWIPE,
        description = "Drag from one point to another, e.g. to scroll a list.",
        parameters = schema(
            listOf(
                "x1" to number("Start x"),
                "y1" to number("Start y"),
                "x2" to number("End x"),
                "y2" to number("End y"),
                "duration_ms" to number("How long the drag takes, default 300"),
            ),
            required = listOf("x1", "y1", "x2", "y2"),
        ),
    )

    val typeText = ToolSpec(
        name = TYPE_TEXT,
        description = "Put text into the focused text field. Replaces the field contents " +
            "unless append is true. This is how you type into the app.",
        parameters = schema(
            listOf(
                "text" to Json.obj("type" to Json.of("string"), "description" to Json.of("Text to enter")),
                "append" to Json.obj(
                    "type" to Json.of("boolean"),
                    "description" to Json.of("Append instead of replacing, default false"),
                ),
            ),
            required = listOf("text"),
        ),
    )

    val pressKey = ToolSpec(
        name = PRESS_KEY,
        description = "Press a system key. One of: back, home, recents, notifications, " +
            "enter, delete, menu.",
        parameters = schema(
            listOf(
                "key" to Json.obj(
                    "type" to Json.of("string"),
                    "description" to Json.of("back | home | recents | notifications | enter | delete | menu"),
                ),
            ),
            required = listOf("key"),
        ),
    )

    val launchApp = ToolSpec(
        name = LAUNCH_APP,
        description = "Open an app by its package name, e.g. com.termux.",
        parameters = schema(
            listOf(
                "package" to Json.obj(
                    "type" to Json.of("string"),
                    "description" to Json.of("Android package name"),
                ),
            ),
            required = listOf("package"),
        ),
    )

    val all: List<ToolSpec> = listOf(
        getScreenTree, takeScreenshot, tap, longPress, swipe, typeText, pressKey, launchApp,
    )

    /** Tool list offered to the model for the current settings. */
    fun forConfig(visionEnabled: Boolean): List<ToolSpec> =
        all.filter { visionEnabled || it.name != TAKE_SCREENSHOT }

    /** Allowed key names for [PRESS_KEY], validated before dispatch. */
    val pressKeyNames: Set<String> = setOf("back", "home", "recents", "notifications", "enter", "delete", "menu")

    private fun number(description: String): Json =
        Json.obj("type" to Json.of("number"), "description" to Json.of(description))

    private fun schema(properties: List<Pair<String, Json>>, required: List<String> = emptyList()): Json.Obj {
        val map = LinkedHashMap<String, Json>()
        properties.forEach { (name, value) -> map[name] = value }
        return Json.obj(
            "type" to Json.of("object"),
            "properties" to Json.Obj(map),
            "required" to Json.Arr(required.map { Json.Str(it) }),
            "additionalProperties" to Json.of(false),
        )
    }
}
