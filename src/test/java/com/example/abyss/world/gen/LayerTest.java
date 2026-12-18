package com.example.abyss.world.gen;

import org.junit.jupiter.api.Test;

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
}
