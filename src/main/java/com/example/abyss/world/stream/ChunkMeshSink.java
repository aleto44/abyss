package com.example.abyss.world.stream;

import com.example.abyss.world.mesh.ChunkMeshData;

/** Receives finished chunk meshes on the main thread (the renderer implements this). */
public interface ChunkMeshSink {

    /** A new or replacement mesh for the chunk. An empty mesh means "draw nothing". */
    void acceptMesh(long pos, ChunkMeshData mesh);

    /** The chunk was unloaded: free its GPU data. */
    void removeMesh(long pos);
}
