# Game concept

A voxel descent game inspired by Made in Abyss. Each run goes deeper for better artifacts,
and the way back up gets harder. The build order is in [`roadmap.md`](roadmap.md).

## 1. World and Exploration
- **Abyss Structure**: A vertically layered voxel abyss, focused downward. As built, it is eight layers from the Surface (+512) to the Deep Extremes (−7,000). The Surface is an island in a deep sea, the top of a cone standing on the sea bed at −1,400, dominated by the pit (2 km across): a green slope (where the town will be) rises from the pit's lip to a tan crater wall of spires, with forested slopes down to beaches. The pit goes down through the first two layers, The Edge (to −800) and Forest Depths (to −1,500): sheer walls broken by overhanging grassy ledges that wind down the pit as four staircases, so it can be walked from the town slope to the bottom of Forest Depths, with grottos and tunnels in the wall behind them; the ledges are forested in Forest Depths, and the pit narrows at the bottom into a terraced funnel. Like the manga's force field, the shaft carries light: walls facing it are lit at any depth, caves away from it are dark, light gets into a cave only as far as its mouth lets it (so a sealed pocket is dark even in the shaft), the air in the shaft glows so it is the brightest place to be, and the view straight up or down fades into a veil (glowing above, dark below), so the surface can't be seen from the depths. Streams run along the ledges and pour off them as waterfalls into the pit. Each layer has its own terrain, palette and haze; see [`../engine/world_generation.md`](../engine/world_generation.md#layers). Each layer should also get its own hazards and creatures.
- **Getting Around**: The first two layers can be walked, down the pit's staircases. Below them the abyss is deliberately not walkable end to end: gaps, sheer drops and places out of reach are what artifacts and tools found on earlier runs are for, so each find opens more of the world.
- **Voxel Mechanics**: Players can mine, build, and manipulate voxels for traversal (e.g., crafting ladders from local materials or digging shelters). Voxels affect physics: unstable ground collapses, water flows dynamically, and environmental hazards like toxic gas pockets or bioluminescent lures interact with the terrain.
- **Artifacts**: Scattered rare items (tools, relics, tech) with procedural rarity. Deeper layers yield better artifacts (e.g., Layer 1: basic tools; Layer 5: reality-bending relics). Finding them requires exploration puzzles, like navigating hidden voxel chambers or solving environmental riddles based on observed patterns (e.g., creature migration paths).

## 2. Core Gameplay Loop: Vertical Exploration and Knowledge Progression
- **Vertical Exploration**: Players start at the surface town (hub for new characters). Goal is to explore deeper for artifacts, but survival relies on knowledge rather than stats/levels. **Players actively traverse up and down the abyss**, establishing camps, retrieving resources from different layers, and navigating between depths. The ascending curse creates risk during upward movement, but does not prevent vertical traversal entirely. No traditional XP; progression is player skill and in-game "journal" system where observations unlock hints (e.g., noting a creature's weakness to light reveals crafting recipes for flares).
- **Knowledge as Mechanic**: The main "fun" comes from learning and applying ecosystem rules. Creatures and environments are complex:
    - Creatures: AI-driven with behaviors (e.g., pack hunters that ambush in fog, symbiotic plants that heal or poison based on interaction). Players must observe (e.g., via a "scan" tool) to learn weaknesses, habitats, or uses (e.g., harvesting a creature's hide for armor).
    - Environment: Hazards like pressure changes, hallucinations, or "curse zones" require knowledge-based counters (e.g., brewing antidotes from foraged voxels). Repeated plays build meta-knowledge: "In Layer 3, avoid red fungi during rain cycles."
- **Improvement Over Runs**: Each run teaches the player more, making subsequent descents faster and deeper. Optional meta-progression: Surface town upgrades (e.g., shared maps from past runs) without breaking hardcore feel.

## 3. Inventory Management

Full design in [`inventory_and_ui.md`](inventory_and_ui.md).

- **Non-Grid System**: Inspired by DayZ but volume/weight-based. Inventory is a "backpack" with total capacity (e.g., 50 units volume, 100kg weight). Items have size/weight stats (e.g., small artifact: 1 unit/0.5kg; large weapon: 10 units/5kg). Over-encumbrance slows movement, increases fall damage, or attracts creatures via noise.
- **Mechanics**: Players can craft bags/containers for extra space, but these take slots too. Dropping items creates persistent voxel "piles" in the world. Artifacts might have synergies (e.g., a relic that reduces weight of similar items).
- **Realism Tie-In**: Ties into knowledge—learning to pack efficiently (e.g., compressing voxels into blocks) is key for deep dives.

## 4. Death and Hardcore Elements
- **Permadeath**: On death, the character is gone. All equipped/carried artifacts drop on the corpse (a persistent voxel entity in the world). The player respawns as a new delver at the surface with basic gear.
- **Retrieval Incentive**: Corpses remain indefinitely, encouraging "rescue runs" to reclaim gear. This creates tension: deeper deaths mean riskier retrievals, but reward knowledge (e.g., mapping paths to avoid past mistakes).
- **Consequences**: Death causes could tie to layers (e.g., starvation, creature attacks, environmental collapse). No saves; procedural generation ensures variety.

## 5. Layers and Ascending Consequences
- **Layers**: 7-10 distinct zones, each with escalating difficulty:
    - Layer 1-2: Tutorial-like, mild hazards, common artifacts.
    - Mid-Layers: Complex ecosystems, rare finds, knowledge puzzles.
    - Deep Layers: Extreme dangers, legendary artifacts, reality-warping effects (e.g., inverted gravity voxels).
- **Ascending Curse**: Like the "Curse of the Abyss," ascending inflicts layer-specific debuffs that worsen with depth ascended from. This creates strategic tension in vertical traversal rather than preventing it entirely:
    - Shallow Ascents: Mild nausea (screen blur, reduced stamina).
    - Mid: Bleeding or hallucinations (phantom creatures, false voxel visuals).
    - Deep: Severe, like organ failure (permanent health loss) or madness (inverted controls).
    - Mechanics: Curse activates on upward movement (e.g., climbing >100m). Counters via knowledge (e.g., artifacts that mitigate, or safe "ascent routes" learned over runs). Creates risk-reward decisions: quick ascent for safety vs. slow careful climb to manage the curse. "Elevator" relics or established safe routes enable faster vertical travel once earned.

## 6. Additional Mechanics
- **Combat/Survival**: Knowledge-based avoidance over direct fights. Craft tools from voxels/artifacts (e.g., traps using creature behaviors).
- **Multiplayer**: Optional co-op for up to 8 players on a shared world, with shared knowledge and synchronized world state (e.g., voxel changes, creature positions). Keep hardcore elements (group wipes drop all gear). Use networking for real-time sync.
- **Win Condition**: No strict end; "win" by reaching arbitrary depths or collecting artifact sets, with endless mode for pros.
- **Pacing**: Sessions last 1-3 hours per run, with quick restarts to emphasize learning.
