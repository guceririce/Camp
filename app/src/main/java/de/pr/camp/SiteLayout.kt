package de.pr.camp

import androidx.compose.ui.graphics.Color

/**
 * Lageplan des Platzes, aus dem Video nachgebaut.
 * Alle Maße in Metern. Wohnwagen ist gesichert, der Rest sind Schätzungen:
 * trage deine echten Maße ein, dann passt sich die Ansicht an.
 * x = Länge nach rechts, y = Tiefe nach hinten, z = Höhe.
 */
fun campSolids(): List<Solid> = listOf(
    Solid("Boden", -2f, -2f, -0.05f, 16f, 14f, 0.05f, Color(0xFF2B3A27), isGround = true),

    // Wohnwagen Stern de Luxe: 7,12 x 2,32 x 2,57 m
    Solid("Wohnwagen", 1f, 2f, 0f, 7.12f, 2.32f, 2.57f, Color(0xFFF1F5F9)),
    Solid("Zierstreifen", 1f, 4.32f, 0.7f, 7.12f, 0.03f, 0.18f, Color(0xFFB45309)),

    // Vorzelt mit Küche und Wohnzimmer (grau-blaues Gewebe)
    Solid("Vorzelt", 2f, 4.4f, 0f, 4f, 2.5f, 2.2f, Color(0xB35B7A99)),

    // Grünes Gerätehaus mit Dach
    Solid("Schuppen", 9f, 0.4f, 0f, 2f, 1.5f, 2.0f, Color(0xFF166534)),
    Solid("Schuppen Dach", 8.9f, 0.3f, 2.0f, 2.2f, 1.7f, 0.1f, Color(0xFF475569)),

    // Vorhang-Kabine mit Pergola-Dach (rosa-weißer Stoff, dunkles Metall)
    Solid("Kabine", 8.6f, 3.0f, 0f, 2.2f, 2.2f, 2.2f, Color(0xCCF3E8EE)),
    Solid("Pergola Dach", 8.4f, 2.8f, 2.25f, 2.6f, 2.6f, 0.08f, Color(0xFF1E293B)),
    Solid("Pergola Stütze 1", 8.4f, 2.8f, 0f, 0.06f, 0.06f, 2.25f, Color(0xFF1F2937)),
    Solid("Pergola Stütze 2", 10.94f, 2.8f, 0f, 0.06f, 0.06f, 2.25f, Color(0xFF1F2937)),
    Solid("Pergola Stütze 3", 8.4f, 5.34f, 0f, 0.06f, 0.06f, 2.25f, Color(0xFF1F2937)),
    Solid("Pergola Stütze 4", 10.94f, 5.34f, 0f, 0.06f, 0.06f, 2.25f, Color(0xFF1F2937)),

    // Gerätebox mit grünem Deckel
    Solid("Gerätebox", 6.6f, 0.8f, 0f, 0.9f, 0.6f, 0.9f, Color(0xFFE7E5E4)),
    Solid("Gerätebox Deckel", 6.6f, 0.8f, 0.9f, 0.9f, 0.6f, 0.06f, Color(0xFF166534)),

    // Lounge-Möbel (Rattan, dunkelbraun) unter der Pergola
    Solid("Lounge", 8.8f, 5.6f, 0f, 2.0f, 0.8f, 0.7f, Color(0xFF3F2A1A)),

    // Holzbank
    Solid("Bank", 3f, 9f, 0f, 1.6f, 0.6f, 0.45f, Color(0xFF8B5A2B)),

    // Holzzaun vor dem Platz
    Solid("Zaun", 0f, 7.2f, 0f, 9f, 0.06f, 0.9f, Color(0xFF8B5A2B))
)

/**
 * Schaltpunkte im Bild. Die Positionen sind Schätzungen:
 * Heidenfeld unter dem Vorzelt, Innenlicht im Wohnwagen, Außenlicht an der Vorzelt-Ecke,
 * Außensteckdose an der Gerätebox.
 */
fun campHotspots(
    heidenfeldOn: Boolean,
    innenOn: Boolean,
    aussenOn: Boolean,
    steckdoseOn: Boolean = false
): List<Hotspot> = listOf(
    Hotspot("heidenfeld", "Heidenfeld", 3.0f, 5.6f, 1.2f, heidenfeldOn),
    Hotspot("inner_light", "Innenlicht", 4.0f, 3.0f, 2.8f, innenOn),
    Hotspot("outer_light", "Außenlicht", 6.0f, 6.95f, 2.3f, aussenOn),
    Hotspot("steckdose", "Außensteckdose", 7.0f, 1.2f, 1.0f, steckdoseOn)
)