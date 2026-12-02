package com.horizonloop.a2ui

import android.content.Context
import androidx.a2ui.compose.runtime.A2uiComponentScope
import androidx.a2ui.compose.runtime.A2uiComponentState
import androidx.a2ui.compose.runtime.A2uiProperty
import androidx.a2ui.compose.runtime.LocalA2uiReadinessEvaluator
import androidx.a2ui.compose.runtime.observeA2uiComponentState
import androidx.a2ui.compose.ui.A2uiCatalog
import androidx.a2ui.compose.ui.A2uiComponent
import androidx.a2ui.compose.ui.A2uiMessageProcessor
import androidx.a2ui.compose.ui.asReadinessEvaluator
import androidx.a2ui.compose.ui.catalog.A2uiBasicCatalogV1
import androidx.a2ui.compose.ui.catalog.toA2uiCatalog
import androidx.a2ui.engine.model.A2uiCoreSurfaceModel
import androidx.a2ui.model.processor.A2uiActionInterceptor
import androidx.a2ui.model.processor.A2uiMessageProcessor
import androidx.a2ui.model.processor.A2uiSurfaceModel
import androidx.a2ui.model.protocol.A2uiException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.horizonloop.a2ui.horizon.horizonSubstitutes
import com.horizonloop.a2ui.horizon.horizonViews
import com.horizonloop.mobile.HzText
import com.horizonloop.mobile.HzTheme
import com.horizonloop.mobile.HzType
import com.horizonloop.mobile.tokens.HzTokens

/**
 * HorizonUI for the A2UI Jetpack Compose renderer (`androidx.a2ui.compose`), drawn with Horizon Mobile.
 *
 * ```
 * val processor = HorizonA2ui.messageProcessor(context)
 * LaunchedEffect(processor) { processor.collectMessages() }
 * A2uiV10.process(processor, agentJson)            // A2UI 1.0 messages from the agent
 * val surfaces by processor.activeSurfaces.collectAsState()
 * HzTheme { surfaces.forEach { HorizonA2uiSurface(it) } }
 * // processor.outboundEvents -> A2uiV10.toAgent(event) -> the agent
 * ```
 */
public object HorizonA2ui {
    /** The HorizonUI catalog: the 18 Basic Catalog components with HorizonUI props, and 46 HorizonUI components. */
    public const val CatalogId: String = "https://horizonui.dev/a2ui/v1/catalog.json"

    /** The A2UI 1.0 Basic Catalog. */
    public const val BasicCatalogId: String = "https://a2ui.org/specification/v1_0/catalogs/basic/catalog.json"

    /**
     * What stands in where Horizon Mobile has no counterpart for a component (component name -> substitute), for
     * the Basic Catalog and the HorizonUI catalog.
     */
    public val substitutes: Map<String, String> get() = basicSubstitutes + horizonSubstitutes

    /**
     * The 18 Basic Catalog components drawn with Horizon Mobile under [catalogId]: [BasicCatalogId] (A2UI 1.0), or
     * `A2uiBasicCatalogV1.CatalogId` for v0.9 agents. The 1.0 props the v0.9 contract lacks (`TextField.placeholder`,
     * `Slider.steps`, `Video.posterUrl`) are added.
     */
    public fun basicCatalog(context: Context, catalogId: String = BasicCatalogId): A2uiCatalog {
        val basic = basicViews(context)
        return A2uiCatalog(
            catalogId = catalogId,
            components = basic.components.map { component ->
                basicExtras[component.name]?.let { WithExtras(component, it) } ?: component
            },
            functions = basic.toA2uiCatalog().functions,
            themeSchema = A2uiBasicCatalogV1.ThemeSchema,
        )
    }

    /**
     * The HorizonUI catalog ([CatalogId], from `catalog.json`): the Basic Catalog views with their HorizonUI props,
     * the HorizonUI components, and the basic functions the catalog declares.
     */
    public fun catalog(context: Context): A2uiCatalog {
        val definition = HorizonCatalogDefinition.shared
        val basic = basicViews(context)
        val basicNames = basic.components.map { it.name }.toSet()
        val components = basic.components.map { component ->
            val def = definition.components[component.name] ?: return@map component
            WithExtras(component, def.properties, def.description.ifEmpty { component.description })
        } + definition.components.filterKeys { it !in basicNames }.map { (name, def) ->
            HorizonComponent(name, def.description, def.properties, horizonViews[name] ?: childrenOnly)
        }
        return A2uiCatalog(
            catalogId = definition.id,
            components = components,
            functions = basic.toA2uiCatalog().functions.filter { it.definition.name in definition.functionNames },
        )
    }

    /** The HorizonUI catalog and the Basic Catalog under its 1.0 and v0.9 ids. */
    public fun catalogs(context: Context): List<A2uiCatalog> = listOf(
        catalog(context),
        basicCatalog(context),
        basicCatalog(context, A2uiBasicCatalogV1.CatalogId),
    )

    /** A renderer message processor for [catalogs]. Feed it A2UI 1.0 with [A2uiV10.process]. */
    public fun messageProcessor(
        context: Context,
        interceptors: List<A2uiActionInterceptor> = emptyList(),
    ): A2uiMessageProcessor = A2uiMessageProcessor(catalogs(context), interceptors)

    /** HorizonUI components without a view (none when the views are complete): drawn as their children. */
    internal val missingViews: List<String>
        get() = HorizonCatalogDefinition.shared.components.keys.filter { it !in BasicNames && it !in horizonViews }

    private val BasicNames = setOf(
        "Text", "Image", "Icon", "Video", "AudioPlayer", "Row", "Column", "List", "Card", "Tabs", "Modal", "Divider",
        "Button", "TextField", "CheckBox", "ChoicePicker", "Slider", "DateTimeInput",
    )

    private fun basicViews(context: Context) = A2uiBasicCatalogV1(
        text = MobileText,
        image = MobileImage,
        icon = MobileIcon,
        video = MobileVideo,
        audioPlayer = MobileAudioPlayer,
        row = MobileRow,
        column = MobileColumn,
        list = MobileList,
        card = MobileCard,
        tabs = MobileTabs,
        modal = MobileModal,
        divider = MobileDivider,
        button = MobileButton,
        textField = MobileTextField,
        checkBox = MobileCheckBox,
        choicePicker = MobileChoicePicker,
        slider = MobileSlider,
        dateTimeInput = MobileDateTimeInput,
        functions = A2uiBasicCatalogV1.Functions(context),
    )

    /** The 1.0 Basic Catalog props the v0.9 contract has no field for. */
    private val basicExtras: Map<String, List<A2uiProperty<*>>> = mapOf(
        "TextField" to listOf(
            A2uiProperty.dynamicString("placeholder", description = "Hint text shown while the field is empty."),
        ),
        "Slider" to listOf(
            A2uiProperty.number("steps", description = "The number of equal steps between min and max."),
        ),
        "Video" to listOf(
            A2uiProperty.dynamicString("posterUrl", description = "An image shown before the video plays."),
        ),
    )

    private val basicSubstitutes: Map<String, String> = mapOf(
        "Image" to "a minimal loader (http(s), data: and file: URLs, no image library) in the variant's frame, " +
            "the sunken fill while it loads",
        "Video" to "the platform VideoView with its MediaController in a flat Horizon card (16:9), the poster and a " +
            "raised play key until it plays",
        "AudioPlayer" to "a flat Horizon card row with a play / pause key driving the platform MediaPlayer",
        "Tabs" to "HzSegmented over the selected tab's content; underline: text tabs over a hairline",
        "Modal" to "a Horizon bottom sheet (HzSheet in a full-screen dialog)",
        "CheckBox" to "a 56dp row with a 22dp sunken box that turns ink with a check (Horizon Mobile has no checkbox)",
        "ChoicePicker" to "HzChip (chips) or an HzListGroup of HzRows with a check mark (checkbox style)",
        "Slider" to "the phone slider drawn from the kit's depths: sunken track, accent fill, raised knob " +
            "(no Horizon Mobile slider)",
        "DateTimeInput" to "a raised value pill in a row opening a Horizon sheet with the platform DatePicker / " +
            "TimePicker",
        "Card" to "HzCard (flat: elevation is not drawn) with the HorizonUI header and footer",
        "Row" to "the shared Row layout on the gap scale; a row of buttons becomes the button bar, a row that does " +
            "not fit stacks, `wrap` flows",
        "Column" to "the shared Column layout on the gap scale (steps of 4dp)",
        "TextField" to "the HzField well; multi-line, secure, number, leading icon and clear key drawn in the same well",
    )

    /** A HorizonUI component without a view: its child and children, top to bottom. */
    private val childrenOnly: @Composable A2uiComponentScope.(HzProps, Modifier) -> Unit = { props, modifier ->
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(HzTokens.Space.sm)) {
            props.child("child")?.let { HzChild(it) }
            props.children().forEach { HzChild(it) }
        }
    }
}

/**
 * Draws [surface] (from [A2uiMessageProcessor.activeSurfaces]) with its catalog's views, inside the host's
 * `HzTheme`. While the root component loads nothing is drawn; when it fails, [onError] draws in its place (the
 * error also reaches the agent through `outboundEvents`).
 */
@Composable
public fun HorizonA2uiSurface(
    surface: A2uiSurfaceModel,
    modifier: Modifier = Modifier,
    onError: @Composable (A2uiException, Modifier) -> Unit = { exception, errorModifier ->
        HzText(
            exception.message ?: "This surface could not be drawn.",
            errorModifier,
            style = HzType.caption,
            color = HzTheme.colors.risk,
        )
    },
) {
    val catalog = (surface as? A2uiCoreSurfaceModel)?.catalog as? A2uiCatalog
        ?: error("HorizonA2uiSurface needs a surface from an androidx.a2ui Compose message processor")
    val readiness = remember(catalog) { catalog.asReadinessEvaluator() }
    CompositionLocalProvider(LocalA2uiReadinessEvaluator provides readiness) {
        when (val root = observeA2uiComponentState(surface)) {
            is A2uiComponentState.Success -> A2uiComponent(root.component, modifier)
            is A2uiComponentState.Error -> onError(root.exception, modifier)
            A2uiComponentState.Loading -> Unit
        }
    }
}
