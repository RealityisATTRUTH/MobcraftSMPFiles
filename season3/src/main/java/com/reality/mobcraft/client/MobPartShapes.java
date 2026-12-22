package com.reality.mobcraft.client;

import com.reality.mobcraft.client.MobParts.Look;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What each mob from beta 5.30 on wears, and the Piglin's snout and tusks: see MobParts for how it's built and moved.
 *
 * To add one, copy the box's texture spot and size from the vanilla model, put its joint where it meets the
 * player and give it a motion. The player's head is a box from (-4, -8, -4) to (4, 0, 4) about the neck, face
 * at -z. The body runs from (-4, 0, -2) to (4, 12, 2), back at +z.
 *
 * The Spider, Llama and Copper Golem also have parts of their own: SpiderLegs, and the chest and rod in
 * CarriedLayer.
 */
final class MobPartShapes {

    private static final Map<String, List<Look>> LOOKS = new HashMap<>();

    private MobPartShapes() {}

    static List<Look> of(String mob) {
        return LOOKS.getOrDefault(mob, List.of());
    }

    private static Look look(String mob, String texture, int width, int height) {
        Look look = new Look(texture, width, height);
        LOOKS.merge(mob, List.of(look), (old, more) -> java.util.stream.Stream.concat(old.stream(), more.stream()).toList());
        return look;
    }

    private static final double QUARTER = Math.PI / 2;

    static {
        farm();
        water();
        wild();
        flyers();
        illagersAndUndead();
        mounts();
        strange();

        // The Piglin's ears are in MobLookLayer. This is the rest of its face.
        Look piglin = look("piglin", "piglin/piglin", 64, 64).whileCursed("piglin/zombified_piglin");
        piglin.head(0, -2, -4).box(31, 1, -2, -2, -1, 4, 4, 1).moves(MobParts.breathe(0.04));
        piglin.pair((look, side) -> look.head(side * 2.6, 0, -4.4).size(1.5).rot(-0.12, 0, side * 0.2)
                .box(2, side > 0 ? 4 : 0, -0.5, -2, -0.5, 1, 2, 1).moves(MobParts.horn()));
    }

    private static void farm() {
        Look chicken = look("chicken", "chicken/chicken_temperate", 64, 32).winged();
        chicken.head(0, -2, -4).box(14, 0, -2, -1, -2, 4, 2, 2).box(14, 4, -1, 1, -1.4, 2, 2, 2).moves(MobParts.hang(0.12, 0.05, 0));
        // The wing box is 1 thick, 4 tall and 6 long. Turned so it hangs down flat against the back.
        chicken.pair((look, side) -> {
            var wing = look.body(side * 1.2, 1.5, 2.6).size(1.45).moves(MobParts.wing(-0.12, 0.2, -1.0, 0.35, 0.5));
            wing.child(0, 0, 0).rot(-QUARTER, side * -QUARTER, 0).box(24, 13, -0.5, 0, 0, 1, 4, 6, 0, side > 0);
            return wing;
        });
        chicken.body(0, 11, 2).size(0.9).rot(0.9, 0, 0).box(0, 9, -2, -1, 0, 4, 3, 3).moves(MobParts.tail(0.13, 0.12));

        Look cow = look("cow", "cow/cow_temperate", 64, 64);
        cow.pair((look, side) -> look.head(side * 4.2, -6.5, -0.5).size(1.5).rot(0, 0, side * 0.35)
                .box(22, 0, -0.5, -3, -0.5, 1, 3, 1).moves(MobParts.horn()));
        cow.pair((look, side) -> look.head(side * 4, -4.8, 0).rot(0, side * -0.3, side * 0.35)
                .box(20, 6, side > 0 ? 0 : -3, -1, -0.5, 3, 2, 1).moves(MobParts.ear()));
        var cowTail = cow.body(0, 10, 2).rot(0.35, 0, 0).box(20, 16, -0.5, 0, -0.5, 1, 7, 1).moves(MobParts.tail(0.09, 0.22));
        cowTail.child(0, 7, 0).box(1, 33, -1, 0, -1, 2, 3, 1).moves(MobParts.tail(0.09, 0.3, 1));

        Look pig = look("pig", "pig/pig_temperate", 64, 64);
        pig.head(0, -1.9, -4).box(16, 16, -2, -1.5, -1, 4, 3, 1).moves(MobParts.breathe(0.05));
        pig.pair((look, side) -> look.head(side * 3, -7.6, -1.5).rot(0.35, 0, side * 0.3).size(1.35)
                .box(8, 1, -1.5, -2, -0.5, 3, 2, 1).moves(MobParts.ear()));
        // A flat drawing of a spring, turned a little so it shows from behind and from the side. The light strands
        // cross in front and the dark ones go round the back.
        var spring = pig.body(0, 9.3, 2.1).rot(0.95, 0.5, 0).moves(MobParts.spring());
        double coil = 1.9;
        for (int i = 0; i < 9; i++) {
            boolean front = i % 2 == 0;
            // Each strand is half a turn and ends where the next one starts.
            spring.child(0, 0.6 + i * coil / 2, front ? 0.06 : -0.06).rot(0, 0, front ? 0.19 : -0.19).size(1 - i * 0.045)
                    .box(front ? 8 : 16, 1, -2.5, -0.5, 0, 5, 1, 0, 0.08, false);
        }

        Look sheep = look("sheep", "sheep/sheep_wool", 64, 32);
        sheep.head(0, -7.4, 0.5).box(28, 8, -4, -2, -3.5, 8, 3, 7, 0.3, false).moves(MobParts.breathe(0.02));
        sheep.body(0, 1, 0).box(28, 8, -4.5, -1, -3, 9, 4, 6, 0.4, false).underArmor().moves(MobParts.breathe(0.015));
        sheep.body(0, 10, 2).box(28, 8, -1.5, -1, 0, 3, 3, 2, 0.3, false).moves(MobParts.tail(0.35, 0.18));
        look("sheep", "sheep/sheep", 64, 32).pair((look, side) -> look.head(side * 4, -4.6, 0).rot(0, side * -0.3, side * 0.45)
                .box(2, 2, side > 0 ? 0 : -3, -1, -0.5, 3, 2, 1).moves(MobParts.ear()));
    }

    private static void water() {
        Look squid = look("squid", "squid/squid", 64, 32);
        for (int i = 0; i < 6; i++) {
            double across = (i - 2.5) * 1.5;
            var arm = squid.body(across, 9.5, 1.8 - Math.abs(across) * 0.25).size(0.85).rot(0.3, 0, -across * 0.06)
                    .box(48, 0, -1, 0, -1, 2, 7, 2).moves(MobParts.hang(0.09, 0.14, i));
            arm.child(0, 6.8, 0).size(0.8).box(48, 9, -1, 0, -1, 2, 7, 2).moves(MobParts.hang(0.09, 0.26, i + 1));
        }

        Look fish = look("fish", "fish/salmon", 32, 32);
        fish.head(0, -7.8, -1.5).size(1.6).box(2, 1, 0, -2, 0, 0, 2, 3).moves(MobParts.horn());
        fish.pair((look, side) -> look.head(side * 4, -3.5, 0).size(1.9).rot(0, 0, side * 0.5)
                .box(side > 0 ? 0 : -4, 0, side > 0 ? 0 : -2, 0, -1, 2, 0, 2).moves(MobParts.ear()));
        var fishTail = fish.body(0, 9.5, 2).size(1.1).rot(-0.15, 0, 0).box(0, 13, -1, -2, 0, 2, 4, 4).moves(MobParts.tail(0.22, 0.2));
        fishTail.child(0, 0, 4).box(20, 10, 0, -2.5, 0, 0, 5, 6).moves(MobParts.tail(0.22, 0.4, 1));

        Look turtle = look("turtle", "turtle/turtle", 128, 64);
        turtle.body(0, 6, 1.6).size(0.56).box(7, 37, -9.5, -10, 0, 19, 20, 6).moves(MobParts.breathe(0.012));
        turtle.body(0, 11.5, 2).rot(0.5, 0, 0).box(5, 4, -1, 0, -0.5, 2, 3, 1).moves(MobParts.tail(0.14, 0.3));

        Look dolphin = look("dolphin", "dolphin/dolphin", 64, 64);
        // Its head, worn like a hood with the nose for a brim.
        dolphin.head(0, -6.6, 0).size(1.12).box(0, 0, -4, -7, -4.2, 8, 7, 6).box(0, 13, -1, -2, -8.2, 2, 2, 4).moves(MobParts.nod());
        dolphin.body(0, 3.5, 2.2).rot(1.05, 0, 0).size(1.15).box(51, 0, -0.5, -0.5, 0, 1, 4, 5).moves(MobParts.horn());
        dolphin.pair((look, side) -> look.body(side * 3.4, 7, 1.6).size(0.95).rot(0.35, side * 0.7, side * 1.75)
                .box(48, 20, -0.5, -4, 0, 1, 4, 7, 0, side > 0).moves(MobParts.ear()));
        var dolphinTail = dolphin.body(0, 10, 1.5).size(0.8).rot(-0.75, 0, 0).box(0, 19, -2, -2.5, 0, 4, 5, 11).moves(MobParts.fluke(0.12, 0.1, 0));
        dolphinTail.child(0, 0, 9).size(1.1).box(19, 20, -5, -0.5, 0, 10, 1, 6).moves(MobParts.fluke(0.12, 0.28, 1));

        Look nautilus = look("nautilus", "nautilus/nautilus", 128, 128);
        nautilus.body(0, 5, 1.6).size(0.52).rot(-QUARTER, 0, 0).box(0, 0, -7, -10, -8, 14, 10, 16).moves(MobParts.breathe(0.015));
        for (int i = 0; i < 4; i++) {
            nautilus.head((i - 1.5) * 1.6, -1.2, -3.8).box(56, 72, -0.5, 0, -0.5, 1, 4, 1).moves(MobParts.hang(0.1, 0.16, i));
        }
    }

    private static void wild() {
        Look cat = look("cat", "cat/cat_tabby", 64, 32);
        cat.pair((look, side) -> look.head(side * 2.6, -7.8, 0).size(1.7)
                .box(side > 0 ? 6 : 0, 10, -0.7, -1, -1, 1, 1, 2, 0.15, false).moves(MobParts.ear()));
        var catTail = cat.body(0, 10, 2).size(1.15).rot(0.9, 0, 0).box(0, 15, -0.5, 0, -0.5, 1, 8, 1).moves(MobParts.tail(0.06, 0.2));
        catTail.child(0, 7.6, 0).rot(0.8, 0, 0).box(4, 15, -0.5, 0, -0.5, 1, 8, 1, -0.02, false).moves(MobParts.tail(0.06, 0.45, 1));

        Look wolf = look("wolf", "wolf/wolf", 64, 32);
        wolf.pair((look, side) -> look.head(side * 2.7, -7.8, 0).size(1.4).box(16, 14, -1, -2, -0.5, 2, 2, 1).moves(MobParts.ear()));
        wolf.body(0, 10, 2).size(1.1).rot(0.7, 0, 0).box(9, 18, -1, 0, -1, 2, 8, 2).moves(MobParts.tail(0.32, 0.3));

        Look fox = look("fox", "fox/fox", 48, 32);
        fox.pair((look, side) -> look.head(side * 2.8, -7.8, 0).size(1.6).box(side > 0 ? 15 : 8, 1, -1, -2, -0.5, 2, 2, 1).moves(MobParts.ear()));
        fox.body(0, 9.5, 1.6).size(1.05).rot(0.65, 0, 0).box(30, 0, -2, 0, -2.5, 4, 9, 5).moves(MobParts.tail(0.08, 0.2));

        Look panda = look("panda", "panda/panda", 64, 64);
        panda.pair((look, side) -> look.head(side * 3.6, -7.4, 0).size(0.75).box(52, 25, -2.5, -4, -0.5, 5, 4, 1).moves(MobParts.ear()));
        panda.body(0, 10, 2).box(16, 26, -1.5, -1, 0, 3, 3, 2, 0.1, false).moves(MobParts.tail(0.2, 0.12));

        Look bear = look("polar_bear", "bear/polarbear", 128, 64);
        bear.pair((look, side) -> look.head(side * 3.2, -7.6, 0).size(1.4).box(26, 0, -1, -2, -0.5, 2, 2, 1, 0, side > 0).moves(MobParts.ear()));
        bear.body(0, 10, 2).box(16, 32, -1.5, -1, 0, 3, 3, 2, 0.1, false).moves(MobParts.tail(0.2, 0.12));

        Look goat = look("goat", "goat/goat", 64, 64);
        goat.pair((look, side) -> look.head(side * 2, -7.5, -1).rot(-0.45, 0, side * 0.18).box(12, 55, -1, -7, -1, 2, 7, 2).moves(MobParts.horn()));
        goat.pair((look, side) -> look.head(side * 4, -5.5, 0).rot(0, side * -0.3, side * 0.4)
                .box(2, 61, side > 0 ? 0 : -3, -1, -0.5, 3, 2, 1, 0, side > 0).moves(MobParts.ear()));
        goat.head(0, -0.6, -4.2).size(0.75).box(23, 52, 0, 0, -1, 0, 7, 5).moves(MobParts.hang(0.1, 0.1, 0));
        goat.body(0, 9.5, 2).rot(2.3, 0, 0).box(8, 6, -1, 0, -0.5, 2, 3, 1).moves(MobParts.tail(0.4, 0.15));

        frog(look("frog", "frog/frog_temperate", 48, 48));

        Look armadillo = look("armadillo", "armadillo/armadillo", 64, 64);
        armadillo.pair((look, side) -> look.head(side * 3, -7, 0).size(1.3).rot(0.19, side * 0.39, side * 0.25)
                .box(side > 0 ? 47 : 43, 10, side > 0 ? 0 : -2, -4, 0, 2, 5, 0).moves(MobParts.ear()));
        // The back plates, turned from lying along the armadillo to standing down the player's back.
        var plates = armadillo.body(0, 0, 2).moves(MobParts.breathe(0.012));
        plates.child(0, 0.2, 0).rot(-QUARTER, 0, 0).box(0, 20, -4, -2, 0, 8, 3, 12, 0.2, false);
        armadillo.body(0, 11, 2.5).size(1.2).rot(0.5, 0, 0).box(44, 53, -0.5, 0, 0, 1, 6, 1).moves(MobParts.tail(0.1, 0.25));

        Look hoglin = look("hoglin", "hoglin/hoglin", 128, 64).whileCursed("hoglin/zoglin");
        hoglin.pair((look, side) -> look.head(side * 3.9, -5.5, 0).size(0.85).rot(0, 0, side * 0.7)
                .box(1, side > 0 ? 6 : 1, side > 0 ? 0 : -6, -1, -2, 6, 1, 4).moves(MobParts.ear()));
        // Each tusk leaves the corner of the mouth sideways, then bends up.
        hoglin.pair((look, side) -> {
            var tusk = look.head(side * 3, -0.6, -4).size(0.68).rot(-0.3, 0, side * 1.15).box(side > 0 ? 1 : 10, 18, -1, -4, -1, 2, 5, 2).moves(MobParts.horn());
            tusk.child(0, -3.6, 0).rot(0, 0, side * -0.95).box(side > 0 ? 1 : 10, 13, -1, -5.5, -1, 2, 6, 2, -0.12, false);
            return tusk;
        });
        hoglin.head(0, -1.4, -4).box(79, 19, -2.5, -1.5, -1, 5, 3, 1).moves(MobParts.breathe(0.05));
        hoglin.body(0, 0, 2).size(0.55).rot(-QUARTER, 0, 0).box(90, 33, 0, -10, 0, 0, 10, 19).moves(MobParts.horn());

        Look sniffer = look("sniffer", "sniffer/sniffer", 192, 192);
        sniffer.pair((look, side) -> look.head(side * 4, -7, 0).size(0.42)
                .box(side > 0 ? 2 : 48, 0, side > 0 ? 0 : -1, 0, -3, 1, 19, 7).moves(MobParts.ear()));
        sniffer.body(0, 5.6, 1.9).size(0.36).box(77, 0, -12.5, -16, 0, 25, 32, 5).moves(MobParts.breathe(0.012));
    }

    /** The whole frog, sitting on the head. Laid out like the vanilla model, with its feet at the joint. */
    private static void frog(Look look) {
        var frog = look.head(0, -8, 0.5).size(0.8).moves(MobParts.breathe(0.012));
        var body = frog.child(0, -2, 4).box(3, 1, -3.5, -2, -8, 7, 3, 9).box(23, 22, -3.5, -1, -8, 7, 0, 9);
        body.child(0, -1, -5).box(26, 5, -3.5, -0.1, -2.9, 7, 2, 3, -0.1, false).moves(MobParts.croak());
        var head = body.child(0, -2, -1).box(23, 13, -3.5, -1, -7, 7, 0, 9).box(0, 13, -3.5, -2, -7, 7, 3, 9).moves(MobParts.nod());
        for (int side : new int[] {1, -1}) {
            boolean left = side > 0;
            head.child(side * 2, -3, -4.5).box(0, left ? 5 : 0, -1.5, -1, -1.5, 3, 2, 3).moves(MobParts.blink());
            body.child(side * 4, -1, -6.5).box(0, left ? 32 : 38, -1, 0, -1, 2, 3, 3)
                    .child(0, 3, left ? -1 : 0).box(left ? 18 : 2, 40, -4, 0.01, left ? -4 : -5, 8, 0, 8);
            frog.child(side * 3.5, -3, 4).box(left ? 14 : 0, 25, left ? -1 : -2, 0, -2, 3, 3, 4)
                    .child(side * 2, 3, 0).box(left ? 2 : 18, 32, -4, 0.01, -4, 8, 0, 8);
        }
    }

    private static void flyers() {
        Look bee = look("bee", "bee/bee", 64, 64).winged();
        bee.pair((look, side) -> look.head(side * 1.8, -6.2, -4).size(1.3).box(2, side > 0 ? 0 : 3, -0.5, -2, -3, 1, 2, 3).moves(MobParts.ear()));
        bee.pair((look, side) -> {
            var wing = look.body(side * 1, 2, 2.6).size(1.2).moves(MobParts.wing(1.2, 0.25, -0.15, 0.4, 0.8));
            wing.child(0, 0, 0).rot(-QUARTER, 0, 0).box(0, 18, side > 0 ? 0 : -9, 0, 0, 9, 0, 6, 0.001, side > 0);
            return wing;
        });
        bee.body(0, 10, 2).size(2).box(26, 7, 0, -0.5, 0, 0, 1, 2).moves(MobParts.tail(0.3, 0.12));

        Look parrot = look("parrot", "parrot/parrot_red_blue", 32, 32).winged();
        parrot.head(0, -7.6, 0.5).size(1.4).rot(-0.22, 0, 0).box(2, 18, 0, -4, -2, 0, 5, 4).moves(MobParts.tail(0.12, 0.08));
        parrot.head(0, -2.2, -4).size(1.6).box(11, 7, -0.5, -1, -0.8, 1, 2, 1).moves(MobParts.breathe(0.04));
        // Wings 5 long and 3 wide, hanging down.
        parrot.pair((look, side) -> {
            var wing = look.body(side * 1.3, 1.6, 2.5).size(1.9).moves(MobParts.wing(-0.1, 0.18, -1.0, 0.35, 0.5));
            wing.child(0, 0, 0).rot(0, side * QUARTER, 0).box(19, 8, -0.5, 0, 0, 1, 5, 3);
            return wing;
        });
        parrot.body(0, 10, 2).size(1.7).rot(0.35, 0, 0).box(22, 1, -1.5, 0, -0.5, 3, 4, 1).moves(MobParts.tail(0.1, 0.14));

        Look allay = look("allay", "allay/allay", 32, 32).winged().glowing();
        allay.pair((look, side) -> {
            var wing = look.body(side * 0.8, 1.6, 2.5).size(1.25).moves(MobParts.wing(1.25, 0.2, 0.1, 0.4, 0.9));
            wing.child(0, 0, 0).rot(0, side * QUARTER, 0).box(16, 14, 0, -0.5, 0, 0, 5, 8);
            return wing;
        });

        Look phantom = look("phantom", "phantom/phantom", 64, 64).winged();
        phantom.pair((look, side) -> {
            var wing = look.body(side * 1.2, 2.5, 2.8).size(0.62).moves(MobParts.wing(-0.75, 0.35, -0.1, 0.35, 0.7));
            wing.child(0, 0, 0).rot(-QUARTER, 0, 0).box(23, 12, side > 0 ? 0 : -6, 0, 0, 6, 2, 9, 0, side < 0);
            wing.child(side * 6, 0, 0).moves(MobParts.wingTip(2.35))
                    .child(0, 0, 0).rot(-QUARTER, 0, 0).box(16, 24, side > 0 ? 0 : -13, 0.5, 0, 13, 1, 9, 0, side < 0);
            return wing;
        });
        var phantomTail = phantom.body(0, 10, 1.6).size(0.85).rot(-0.7, 0, 0).box(3, 20, -1.5, -1, 0, 3, 2, 6).moves(MobParts.fluke(0.08, 0.12, 0));
        phantomTail.child(0, -0.5, 6).box(4, 29, -0.5, 0, 0, 1, 1, 6).moves(MobParts.fluke(0.08, 0.2, 1));
    }

    private static void illagersAndUndead() {
        for (String mob : List.of("pillager", "vindicator")) {
            Look illager = look(mob, "illager/" + mob, 64, 64);
            illager.head(0, -3, -4).box(24, 0, -1, 0, -2, 2, 4, 2).moves(MobParts.hang(0.07, 0.04, 0));
            // The bottom of the coat, in three pieces at the back.
            for (int i = 0; i < 3; i++) {
                illager.body((i - 1) * 2.7, 11, 2.2).box(21 + i * 3, 50, -1.35, 0, 0, 2.7, 8, 0).moves(MobParts.hang(0.07, 0.09, i));
            }
        }

        Look witch = look("witch", "witch/witch", 64, 128);
        witch.head(0, -3, -4).box(24, 0, -1, 0, -2, 2, 4, 2).box(0, 0, 0, 1.5, -2.6, 1, 1, 1, -0.2, false).moves(MobParts.hang(0.12, 0.07, 0));
        var brim = witch.head(0, -8, 0).box(0, 64, -5, -2, -5, 10, 2, 10, 0.15, false).moves(MobParts.horn());
        var middle = brim.child(0, -2, 0).rot(-0.05, 0, 0.03).box(0, 76, -3.5, -4, -3.5, 7, 4, 7).moves(MobParts.tail(0.06, 0.03, 1));
        var top = middle.child(0, -3.8, 0).rot(-0.15, 0, 0.06).box(0, 87, -2, -4, -2, 4, 4, 4).moves(MobParts.tail(0.06, 0.07, 2));
        top.child(0, -3.6, 0).rot(-0.35, 0, 0.12).box(0, 95, -0.5, -2.5, -0.5, 1, 2, 1, 0.25, false).moves(MobParts.tail(0.06, 0.16, 3));

        // Torn strips of the zombie's shirt.
        Look zombie = look("zombie", "zombie/zombie", 64, 64);
        double[] lengths = {6, 4, 7, 5};
        for (int i = 0; i < 4; i++) {
            zombie.body(-3 + i * 2, 10.8, 2.2).box(32 + i * 2, 20, -1, 0, 0, 2, lengths[i], 0).moves(MobParts.hang(0.06, 0.1, i));
            zombie.body(-3 + i * 2, 10.8, -2.2).box(20 + i * 2, 20, -1, 0, 0, 2, lengths[3 - i] - 1, 0).moves(MobParts.hang(0.06, 0.1, i + 4));
        }

        // A little skull hung from the belt, and black ribs over the chest.
        Look wither = look("wither_skeleton", "skeleton/wither_skeleton", 64, 32);
        wither.body(0, 0, 0).box(16, 16, -4, 0, -2, 8, 12, 4, 0.35, false).underArmor().moves(MobParts.breathe(0.01));
        wither.body(3, 10.8, 3.4).side(0).size(0.45).box(0, 0, -4, 0.5, -4, 8, 8, 8).moves(MobParts.hang(0.09, 0.14, 0));
    }

    private static void mounts() {
        Look horse = look("horse", "horse/horse_brown", 64, 64);
        horse.pair((look, side) -> look.head(side * 2.4, -7.8, 0).size(1.4).rot(0, 0, side * 0.12).box(19, 16, -1, -3, -0.5, 2, 3, 1).moves(MobParts.ear()));
        horse.head(0, -8.4, 3.4).box(56, 36, -1, 0, 0, 2, 11, 2).moves(MobParts.hang(0.08, 0.04, 0));
        horse.body(0, 9.5, 1.6).size(0.95).rot(0.5, 0, 0).box(42, 36, -1.5, 0, 0, 3, 14, 4).moves(MobParts.tail(0.09, 0.2));

        Look camel = look("camel", "camel/camel", 128, 128);
        camel.pair((look, side) -> look.head(side * 3.8, -7, 0).size(1.2).rot(0, 0, side * -0.35)
                .box(side > 0 ? 45 : 67, 0, side > 0 ? 0 : -3, -0.5, -1, 3, 1, 2).moves(MobParts.ear()));
        camel.body(0, 1, 1.8).size(0.75).rot(-QUARTER, 0, 0).box(74, 0, -4.5, -5, 0, 9, 5, 11).moves(MobParts.breathe(0.02));
        camel.body(0, 10, 2.2).size(0.75).rot(0.25, 0, 0).box(122, 0, -1.5, 0, 0, 3, 14, 0).moves(MobParts.tail(0.1, 0.25));

        Look llama = look("llama", "llama/llama_creamy", 128, 64);
        llama.pair((look, side) -> look.head(side * 2.5, -7.8, 0).box(17, 0, -1.5, -3, -1, 3, 3, 2).moves(MobParts.ear()));
        llama.body(0, 10.5, 2).rot(0.7, 0, 0).box(37, 12, -1.5, 0, -1, 3, 5, 2).moves(MobParts.tail(0.15, 0.2));

        Look strider = look("strider", "strider/strider", 64, 128).whileCursed("strider/strider_cold");
        double[] roll = {-0.95, -0.35, 0.3};
        for (int i = 0; i < 3; i++) {
            int row = i;
            strider.pair((look, side) -> look.head(side * 3.9, -7.6 + row * 2.4, -3.6).size(0.5).rot(0, 0, side * roll[row])
                    .box(16, 33 + row * 16, side > 0 ? 0 : -12, 0, 0, 12, 0, 16, 0, side < 0).moves(MobParts.ear()));
        }

        Look ravager = look("ravager", "illager/ravager", 128, 128);
        // The beast's head worn as a hood, tipped back, with the jaw under the chin so the face looks out of its mouth.
        var beast = ravager.head(0, -5, 1).size(0.58).rot(-0.12, 0, 0)
                .box(0, 0, -8, -20, -9, 16, 20, 16).box(0, 0, -2, -6, -13, 4, 8, 4).moves(MobParts.nod());
        for (int side : new int[] {1, -1}) {
            beast.child(side * 9, -14, -3).side(side).rot(1.1, 0, side * 0.12).box(74, 55, -1, -14, -2, 2, 14, 4, 0, side > 0).moves(MobParts.horn());
        }
        ravager.head(0, 0.2, 1.4).size(0.58).box(0, 36, -8, 0, -16, 16, 3, 16).moves(MobParts.jaw());
        ravager.body(0, 0, 0).stretch(0.62, 0.62, 0.5).box(0, 91, -7, 0, -5.5, 14, 6, 11, 0.4, false).underArmor().moves(MobParts.breathe(0.012));
        ravager.body(0, 9.5, 2).rot(0.4, 0, 0).size(1.2).box(68, 73, -1, 0, -1, 2, 8, 2).moves(MobParts.tail(0.08, 0.2));
    }

    private static void strange() {
        // The carved pumpkin on top is a real block, see CarriedLayer.
        Look golem = look("snow_golem", "snow_golem/snow_golem", 64, 64);
        golem.head(0, -7.6, 0).box(0, 16, -4, -1.6, -4, 8, 2, 8, 0.3, false).moves(MobParts.breathe(0.01));
        golem.body(0, 0, 0).stretch(0.94, 1.12, 0.56).box(0, 16, -5, 0, -5, 10, 10, 10).underArmor().moves(MobParts.breathe(0.012));
        golem.body(0, 10.5, 0).stretch(0.86, 0.3, 0.6).box(0, 36, -6, 0, -6, 12, 12, 12).underArmor().moves(MobParts.breathe(0.012));
        golem.pair((look, side) -> {
            var arm = look.body(side * 3, 2.5, 1.5).rot(0, side * -0.4, side * -0.5).size(0.95)
                    .box(32, 0, side > 0 ? -1 : -11, -1, -1, 12, 2, 2, -0.5, side < 0).moves(MobParts.creak());
            // Two twigs for fingers.
            for (double turn : new double[] {-0.7, 0.6}) {
                arm.child(side * 8, 0, 0).rot(0, 0, side * turn).box(32, 0, side > 0 ? -0.5 : -3.5, -1, -1, 4, 2, 2, -0.55, side < 0);
            }
            return arm;
        });

        // A whole endermite's worth of body behind you, each piece smaller than the last, curling up at the end.
        Look endermite = look("endermite", "endermite/endermite", 64, 32);
        var link = endermite.body(0, 9.6, 0.8).rot(-0.45, 0, 0).size(0.85).box(0, 5, -3, -2, 0, 6, 4, 5).moves(MobParts.wriggle(0));
        for (int i = 1; i < 6; i++) {
            link = link.child(0, 0, 4.3).rot(0.16, 0, 0).size(0.84).box(0, 5, -3, -2, 0, 6, 4, 5).moves(MobParts.wriggle(i));
        }
        link.child(0, 0, 5).box(0, 14, -1.5, -1.5, 0, 3, 3, 1).box(0, 18, -0.5, -1, 1, 1, 2, 1);

        // The whole slime, face and all. The jelly around it is drawn after the inside, so the face shows through.
        look("slime", "slime/slime", 64, 32).head(0, -7.9, 0).size(0.9)
                .box(0, 16, -3, -7, -3, 6, 6, 6).box(32, 0, -3.25, -6, -3.5, 2, 2, 2).box(32, 4, 1.25, -6, -3.5, 2, 2, 2)
                .box(32, 8, 0, -3, -3.5, 1, 1, 1).moves(MobParts.hop());
        look("slime", "slime/slime", 64, 32).clear().head(0, -7.9, 0).size(0.9).box(0, 0, -4, -8, -4, 8, 8, 8).moves(MobParts.hop());

        Look creaking = look("creaking", "creaking/creaking", 64, 64);
        creaking.pair((look, side) -> look.head(side * 2.5, -6.5, 0.5).size(1)
                .box(side > 0 ? 12 : 34, side > 0 ? 40 : 12, side > 0 ? 0 : -9, -13, 0, 9, 14, 0).moves(MobParts.creak()));
        creaking.head(0, -7.8, 0).box(28, 31, -3, -3, -3, 6, 3, 6).moves(MobParts.creak());
    }
}
