package com.example.abyss.world.gen;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LayerTest {

    @Test
    void forYClampsAboveAndBelowDefinedRanges() {
        assertEquals(Layer.SURFACE, Layer.forY(Layer.SURFACE.getYStart() + 200));
        assertEquals(Layer.THE_SOURCE, Layer.forY(Layer.BOTTOM - 200));
    }

    @Test
    void layersAreContiguousDownToTheBottom() {
        Layer[] layers = Layer.values();
        for (int i = 0; i < layers.length - 1; i++) {
            assertEquals(layers[i].getYEnd(), layers[i + 1].getYStart(), layers[i] + " / " + layers[i + 1]);
        }
        assertEquals(Layer.BOTTOM, layers[layers.length - 1].getYEnd());
    }

    @Test
    void forYCoversEveryLayerInterior() {
        for (Layer layer : Layer.values()) {
            int interiorY = (layer.getYStart() + layer.getYEnd()) / 2;
            assertEquals(layer, Layer.forY(interiorY), "Expected interior y to resolve to " + layer);
        }
    }

    @Test
    void forYHandsBoundaryToDeeperLayer() {
        Layer[] layers = Layer.values();
        for (int i = 0; i < layers.length - 1; i++) {
            int boundaryY = layers[i].getYEnd();
            assertEquals(layers[i + 1], Layer.forY(boundaryY), "Boundary should resolve to deeper layer at y=" + boundaryY);
            assertEquals(layers[i], Layer.forY(boundaryY + 1), "One voxel above boundary should stay in shallower layer at y=" + (boundaryY + 1));
        }
    }

    @Test
    void findMatchesNamesLoosely() {
        assertEquals(List.of(Layer.THE_EDGE), Layer.find("edge"));
        assertEquals(List.of(Layer.THE_EDGE), Layer.find("The Edge"));
        assertEquals(List.of(Layer.HANGING_GARDENS), Layer.find("hanging_gardens"));
        assertEquals(List.of(Layer.HANGING_GARDENS), Layer.find("gardens"));
        assertEquals(List.of(Layer.FOREST_DEPTHS), Layer.find("forest"));
        assertEquals(List.of(Layer.UPSIDE_DOWN_FOREST), Layer.find("upside-down"));
        assertEquals(List.of(Layer.CLOUD_FLOOR), Layer.find("CLOUD"));
        assertEquals(List.of(Layer.SURFACE), Layer.find("1"));
        assertEquals(List.of(Layer.THE_SOURCE), Layer.find("12"));
    }

    @Test
    void findReturnsEveryCandidateOrNone() {
        assertEquals(List.of(Layer.SURFACE, Layer.THE_SPLINTERS, Layer.THE_SOURCE), Layer.find("s"));
        assertEquals(List.of(), Layer.find("moon"));
        assertEquals(List.of(), Layer.find("13"));
        assertEquals(List.of(), Layer.find(""));
    }

    @Test
    void displayNamesReadAsWords() {
        assertEquals("Hanging Gardens", Layer.HANGING_GARDENS.displayName());
        assertEquals("The Edge", Layer.THE_EDGE.displayName());
    }
}
