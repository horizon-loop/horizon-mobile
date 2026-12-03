package com.horizonloop.a2ui

import com.horizonloop.a2ui.core.A2uiData
import com.horizonloop.a2ui.core.Catalog

/**
 * A2UI 1.0 with HorizonUI on Compose: the catalogs, the default renderers of this platform's kit and what stands in
 * where the kit has no counterpart.
 *
 * ```
 * val session = remember { A2uiSession(onSend = { agent.send(it.text) }) }
 * LaunchedEffect(agent) { agent.messages.collect { session.process(it) } }   // A2UI 1.0 from the agent
 * HzTheme { session.surfaceIds.forEach { HorizonA2uiSurface(session, it) } }
 * ```
 */
public object HorizonA2ui {
    /** The HorizonUI catalog: the 18 Basic Catalog components with HorizonUI props, and 49 HorizonUI components. */
    public const val CatalogId: String = "https://horizonui.dev/a2ui/v1/catalog.json"

    /** The A2UI 1.0 Basic Catalog. */
    public const val BasicCatalogId: String = "https://a2ui.org/specification/v1_0/catalogs/basic/catalog.json"

    /** The protocol version agents send and receive. */
    public const val Version: String = "1.0"

    /** The HorizonUI catalog ([CatalogId], `catalog.json` synced from the web library). */
    public fun catalog(): Catalog = Catalog.horizon()

    /** The A2UI 1.0 Basic Catalog ([BasicCatalogId]). */
    public fun basicCatalog(): Catalog = Catalog.basic()

    /** The catalogs a session accepts by default: the HorizonUI catalog and the Basic Catalog. */
    public fun catalogs(): List<Catalog> = listOf(catalog(), basicCatalog())

    /**
     * The HorizonUI catalog document as JSON text, with the `instructions` for an agent's system prompt (also in the
     * JVM jars as `com/horizonloop/a2ui/catalog.json`).
     */
    public val catalogJson: String get() = A2uiData.HORIZON_CATALOG

    /** The views of this platform's kit: Horizon Mobile on Android and iOS, Horizon Desktop on desktop. */
    public val renderers: A2uiRenderers get() = platformRenderers

    /**
     * What stands in where this platform's kit has no counterpart for a component (component name -> substitute),
     * for the Basic Catalog and the HorizonUI catalog.
     */
    public val substitutes: Map<String, String> get() = platformSubstitutes
}

/** The kit's views (mobileMain: Horizon Mobile; desktopMain: Horizon Desktop). */
internal expect val platformRenderers: A2uiRenderers

internal expect val platformSubstitutes: Map<String, String>
