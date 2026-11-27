package com.reality.mobcraft.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

final class ColossusModelParts {
    private ColossusModelParts() {
    }

    static LayerDefinition create(String name) {
        String path = "/assets/mobcraft/boss/" + name + ".txt";

        try {
            LayerDefinition var16;
            try (InputStream in = ColossusModelParts.class.getResourceAsStream(path)) {
                if (in == null) {
                    throw new IllegalStateException("missing " + path);
                }

                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String[] size = reader.readLine().trim().split(" ");
                MeshDefinition mesh = new MeshDefinition();
                List<PartDefinition> parts = new ArrayList<>();

                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.isBlank()) {
                        String[] groups = line.split("\\|");
                        String[] h = groups[0].trim().split(" ");
                        CubeListBuilder cubes = CubeListBuilder.create();

                        for (int i = 1; i < groups.length; i++) {
                            String[] b = groups[i].trim().split(" ");
                            cubes.texOffs(Integer.parseInt(b[0]), Integer.parseInt(b[1])).addBox(f(b[2]), f(b[3]), f(b[4]), f(b[5]), f(b[6]), f(b[7]));
                        }

                        int parent = Integer.parseInt(h[1]);
                        PartDefinition owner = parent < 0 ? mesh.getRoot() : parts.get(parent);
                        parts.add(owner.addOrReplaceChild(h[0], cubes, PartPose.offsetAndRotation(f(h[2]), f(h[3]), f(h[4]), f(h[5]), f(h[6]), f(h[7]))));
                    }
                }

                var16 = LayerDefinition.create(mesh, Integer.parseInt(size[0]), Integer.parseInt(size[1]));
            }

            return var16;
        } catch (IOException var15) {
            throw new IllegalStateException("couldn't read " + path, var15);
        }
    }

    private static float f(String s) {
        return Float.parseFloat(s);
    }
}
