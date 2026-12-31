    // -----------------------------------------------------------------------
    // Character / prop builders
    // -----------------------------------------------------------------------

    void drawChibi(float x, float baseY, float z, float facingRad, bool moving, float walkCycle, float scale,
                   const Vec4& skin, const Vec4& top, const Vec4& bottom, const Vec4& hair, const Vec4& accent, float hop) {
        const float fdeg = facingRad * kRad2Deg;
        const float c = cosf(facingRad);
        const float s = sinf(facingRad);
        const float bob = moving ? fabsf(sinf(walkCycle)) * 0.09f * scale : 0.f;
        const float swing = moving ? sinf(walkCycle) : 0.f;
        const float y = baseY + hop + bob;
        auto WX = [&](float ox, float oz) { return x + (c * ox + s * oz) * scale; };
        auto WZ = [&](float ox, float oz) { return z + (-s * ox + c * oz) * scale; };

        // Legs with walk swing
        const float lLift = swing > 0.f ? swing * 0.14f * scale : 0.f;
        const float rLift = swing < 0.f ? -swing * 0.14f * scale : 0.f;
        drawBox(WX(-0.17f, 0.f), y + lLift, WZ(-0.17f, 0.f), 0.24f * scale, 0.42f * scale, 0.25f * scale, fdeg, bottom);
        drawBox(WX(0.17f, 0.f), y + rLift, WZ(0.17f, 0.f), 0.24f * scale, 0.42f * scale, 0.25f * scale, fdeg, bottom);
        // Torso + accent sash
        drawBox(x, y + 0.40f * scale, z, 0.56f * scale, 0.58f * scale, 0.34f * scale, fdeg, top);
        drawBox(x, y + 0.42f * scale, z, 0.60f * scale, 0.10f * scale, 0.38f * scale, fdeg, accent);
        // Arms
        const float armSwing = swing * 0.10f * scale;
        drawBox(WX(-0.38f, 0.f), y + 0.52f * scale - armSwing, WZ(-0.38f, 0.f), 0.15f * scale, 0.42f * scale, 0.18f * scale, fdeg, top);
        drawBox(WX(0.38f, 0.f), y + 0.52f * scale + armSwing, WZ(0.38f, 0.f), 0.15f * scale, 0.42f * scale, 0.18f * scale, fdeg, top);
        // Head + hair cap
        drawSphere(x, y + 1.22f * scale, z, 0.60f * scale, skin);
        drawSphere(x - s * 0.05f * scale, y + 1.36f * scale, z - c * 0.05f * scale, 0.62f * scale, hair);
    }

    void drawJeep(float x, float z, float rotYDeg, const Vec4& primary, const Vec4& accent, const Vec4& roof, float s) {
        const float r = rotYDeg * kDeg2Rad;
        const float c = cosf(r), sn = sinf(r);
        auto WX = [&](float ox, float oz) { return x + (c * ox + sn * oz) * s; };
        auto WZ = [&](float ox, float oz) { return z + (-sn * ox + c * oz) * s; };
        const Vec4 dark = v4(0.16f, 0.17f, 0.2f);
        // Wheels
        drawBox(WX(-0.78f, 0.56f), 0.f, WZ(-0.78f, 0.56f), 0.52f * s, 0.42f * s, 0.26f * s, rotYDeg, dark);
        drawBox(WX(0.78f, 0.56f), 0.f, WZ(0.78f, 0.56f), 0.52f * s, 0.42f * s, 0.26f * s, rotYDeg, dark);
        drawBox(WX(-0.78f, -0.56f), 0.f, WZ(-0.78f, -0.56f), 0.52f * s, 0.42f * s, 0.26f * s, rotYDeg, dark);
        drawBox(WX(0.78f, -0.56f), 0.f, WZ(0.78f, -0.56f), 0.52f * s, 0.42f * s, 0.26f * s, rotYDeg, dark);
        // Body, window band, roof
        drawBox(x, 0.35f * s, z, 2.7f * s, 0.8f * s, 1.22f * s, rotYDeg, primary);
        drawBox(x, 0.86f * s, z, 1.9f * s, 0.34f * s, 1.26f * s, rotYDeg, v4(0.72f, 0.88f, 0.95f));
        drawBox(x, 1.18f * s, z, 2.85f * s, 0.16f * s, 1.38f * s, rotYDeg, roof);
        // Front hood accent + bumper
        drawBox(WX(1.2f, 0.f), 0.42f * s, WZ(1.2f, 0.f), 0.32f * s, 0.3f * s, 1.1f * s, rotYDeg, accent);
    }

    void drawTricycle(const VehicleDraw& v, float t) {
        const Vec4 pr = v4(v.pr, v.pg, v.pb);
        const Vec4 ac = v4(v.ar, v.ag, v.ab);
        const Vec4 roof = v4(v.rr, v.rg, v.rb);
        const Vec4 dark = v4(0.16f, 0.17f, 0.2f);
        const float bob = sinf(t * 9.f + v.x) * 0.015f;
        drawBox(v.x, 0.f, v.z, 1.6f, 0.5f + bob, 0.82f, 0.f, pr);
        drawBox(v.x - 0.15f, 0.45f, v.z, 1.25f, 0.1f, 1.35f, 0.f, roof);
        drawBox(v.x - 0.15f, 0.55f, v.z, 0.08f, 0.5f, 0.08f, 0.f, dark);
        drawBox(v.x - 0.15f, 0.55f, v.z + 0.55f, 0.08f, 0.5f, 0.08f, 0.f, dark);
        drawBox(v.x - 0.15f, 0.55f, v.z - 0.55f, 0.08f, 0.5f, 0.08f, 0.f, dark);
        drawBox(v.x + 0.4f, 0.5f, v.z, 0.6f, 0.62f, 0.78f, 0.f, ac);
        drawBox(v.x, 0.f, v.z + 0.46f, 0.46f, 0.26f, 0.2f, 0.f, dark);
        drawBox(v.x - 0.55f, 0.f, v.z, 0.46f, 0.26f, 0.2f, 0.f, dark);
        drawBox(v.x + 0.55f, 0.f, v.z, 0.46f, 0.26f, 0.2f, 0.f, dark);
    }

    void drawBuilding(const BuildingDraw& b, float t) {
        const float x = b.x, z = b.z, s = b.scale;
        const Vec4 prim = v4(b.pr, b.pg, b.pb);
        const Vec4 acc = v4(b.ar, b.ag, b.ab);
        const Vec4 wall = v4(0.93f, 0.86f, 0.72f);
        const Vec4 wood = v4(0.78f, 0.62f, 0.43f);
        const Vec4 darkWood = v4(0.42f, 0.32f, 0.24f);
        const Vec4 straw = v4(0.87f, 0.72f, 0.42f);
        const Vec4 door = v4(0.47f, 0.33f, 0.22f);
        const Vec4 glass = v4(0.72f, 0.88f, 0.95f);
        switch (b.kind) {
        case 0: // BAHAY_KUBO
            drawBox(x, 0.f, z, 2.6f * s, 1.55f * s, 2.4f * s, 0.f, wall);
            drawPyramid(x, 1.55f * s, z, 3.5f * s, 1.45f * s, 3.3f * s, 0.f, straw);
            drawBox(x, 0.f, z + 1.21f * s, 0.8f * s, 1.1f * s, 0.08f * s, 0.f, door);
            break;
        case 1: // SARI_SARI
            drawBox(x, 0.f, z, 3.1f * s, 1.95f * s, 2.7f * s, 0.f, prim);
            drawPyramid(x, 1.95f * s, z, 3.9f * s, 1.1f * s, 3.4f * s, 0.f, acc);
            drawBox(x, 1.35f * s, z + 1.52f * s, 2.7f * s, 0.14f * s, 0.9f * s, 0.f, acc);
            drawBox(x - 0.7f * s, 0.f, z + 1.36f * s, 0.8f * s, 1.15f * s, 0.08f * s, 0.f, glass);
            drawBox(x + 0.7f * s, 0.f, z + 1.36f * s, 0.8f * s, 1.15f * s, 0.08f * s, 0.f, door);
            break;
        case 2: // CONCRETE_HOUSE
            drawBox(x, 0.f, z, 3.0f * s, 1.85f * s, 2.7f * s, 0.f, prim);
            drawPyramid(x, 1.85f * s, z, 3.7f * s, 1.05f * s, 3.3f * s, 0.f, acc);
            drawBox(x, 0.f, z + 1.36f * s, 0.85f * s, 1.2f * s, 0.08f * s, 0.f, door);
            drawBox(x - 0.9f * s, 0.7f * s, z + 1.36f * s, 0.7f * s, 0.65f * s, 0.08f * s, 0.f, glass);
            break;
        case 3: // BARANGAY_HALL
            drawBox(x, 0.f, z, 5.6f * s, 2.5f * s, 4.0f * s, 0.f, prim);
            drawPyramid(x, 2.5f * s, z, 6.8f * s, 1.3f * s, 5.0f * s, 0.f, acc);
            for (int i = -1; i <= 1; ++i) {
                drawCylinder(x + i * 1.7f * s, 0.f, z + 2.15f * s, 0.35f * s, 2.2f * s, v4(1.f, 1.f, 1.f));
            }
            drawBox(x, 0.f, z + 2.02f * s, 1.1f * s, 1.5f * s, 0.08f * s, 0.f, door);
            drawCylinder(x, 3.75f * s, z, 0.1f * s, 2.4f * s, v4(0.78f, 0.76f, 0.72f));
            drawBox(x, 5.1f * s, z + 0.5f * s, 1.0f * s, 0.55f * s, 0.05f * s, 0.f, v4(0.2f, 0.3f, 0.8f));
            drawBox(x, 4.6f * s, z + 0.5f * s, 1.0f * s, 0.5f * s, 0.05f * s, 0.f, v4(0.85f, 0.2f, 0.2f));
            break;
        case 4: // GARDEN_PLOT
            drawBox(x, 0.f, z, 4.9f * s, 0.16f, 4.1f * s, 0.f, prim);
            for (int ix = -1; ix <= 1; ++ix) {
                for (int iz = -1; iz <= 1; ++iz) {
                    drawSphere(x + ix * 1.35f * s, 0.42f, z + iz * 1.15f * s, 0.55f * s, acc);
                }
            }
            break;
        case 5: // MINI_STALL
            drawBox(x, 0.f, z, 2.4f * s, 1.0f * s, 1.5f * s, 0.f, prim);
            drawBox(x, 1.0f * s, z - 0.6f * s, 0.12f * s, 1.2f * s, 0.12f * s, 0.f, wood);
            drawBox(x, 1.0f * s, z + 0.6f * s, 0.12f * s, 1.2f * s, 0.12f * s, 0.f, wood);
            drawBox(x, 2.2f * s, z, 2.8f * s, 0.16f * s, 2.0f * s, 0.f, acc);
            break;
        case 6: // FISHBALL_CART
            drawBox(x, 0.2f, z, 1.7f * s, 0.8f * s, 1.0f * s, 0.f, prim);
            drawBox(x, 1.0f * s, z, 2.0f * s, 0.12f * s, 1.2f * s, 0.f, acc);
            drawCylinder(x - 0.55f * s, 0.f, z + 0.55f * s, 0.5f * s, 0.12f * s, darkWood);
            drawCylinder(x + 0.55f * s, 0.f, z + 0.55f * s, 0.5f * s, 0.12f * s, darkWood);
            break;
        case 7: // BENCH
            drawBox(x, 0.35f * s, z, 2.0f * s, 0.16f * s, 0.6f * s, 0.f, wood);
            drawBox(x, 0.5f * s, z - 0.28f * s, 2.0f * s, 0.55f * s, 0.12f * s, 0.f, wood);
            drawBox(x - 0.8f * s, 0.f, z, 0.14f * s, 0.4f * s, 0.5f * s, 0.f, darkWood);
            drawBox(x + 0.8f * s, 0.f, z, 0.14f * s, 0.4f * s, 0.5f * s, 0.f, darkWood);
            break;
        case 8: // PARADAHAN_ARCH
            drawBox(x - 3.3f * s, 0.f, z, 0.8f * s, 3.2f * s, 0.8f * s, 0.f, prim);
            drawBox(x + 3.3f * s, 0.f, z, 0.8f * s, 3.2f * s, 0.8f * s, 0.f, prim);
            drawBox(x, 3.2f * s, z, 7.6f * s, 0.7f * s, 0.9f * s, 0.f, acc);
            drawPyramid(x - 3.3f * s, 3.9f * s, z, 1.1f * s, 0.6f * s, 1.1f * s, 0.f, acc);
            drawPyramid(x + 3.3f * s, 3.9f * s, z, 1.1f * s, 0.6f * s, 1.1f * s, 0.f, acc);
            break;
        case 9: // SIGNPOST
            drawCylinder(x, 0.f, z, 0.16f * s, 2.1f * s, darkWood);
            drawBox(x, 1.7f * s, z, 1.3f * s, 0.55f * s, 0.12f * s, 0.f, prim);
            break;
        case 10: // WOODEN_BRIDGE
            drawBox(x, 0.3f, z, 6.4f * s, 0.22f, 5.2f * s, 0.f, wood);
            for (int side = -1; side <= 1; side += 2) {
                drawBox(x + side * 2.9f * s, 0.52f, z - 1.8f * s, 0.25f, 0.85f, 0.25f, 0.f, darkWood);
                drawBox(x + side * 2.9f * s, 0.52f, z + 1.8f * s, 0.25f, 0.85f, 0.25f, 0.f, darkWood);
                drawBox(x + side * 2.9f * s, 1.12f, z, 0.16f, 0.16f, 4.1f * s, 0.f, darkWood);
            }
            break;
        case 11: // BANGKA_BOAT
            drawBox(x, 0.16f, z, 3.8f * s, 0.5f * s, 0.85f * s, 0.f, prim);
            drawBox(x, 0.62f * s, z - 0.95f * s, 3.0f * s, 0.12f * s, 0.16f * s, 0.f, acc);
            drawBox(x, 0.62f * s, z + 0.95f * s, 3.0f * s, 0.12f * s, 0.16f * s, 0.f, acc);
            drawBox(x - 0.8f * s, 0.55f * s, z, 0.12f, 0.12f, 2.3f * s, 0.f, wood);
            drawBox(x + 0.8f * s, 0.55f * s, z, 0.12f, 0.12f, 2.3f * s, 0.f, wood);
            break;
        case 12: // LAMP_POST
            drawCylinder(x, 0.f, z, 0.14f * s, 3.1f * s, v4(0.25f, 0.27f, 0.32f));
            drawSphere(x, 3.25f * s, z, 0.42f * s, v4(1.0f, 0.9f, 0.55f));
            break;
        default:
            drawBox(x, 0.f, z, 2.2f * s, 1.6f * s, 2.2f * s, 0.f, prim);
            break;
        }
        (void)t;
    }

    void drawTree(const TreeDraw& tr, float t) {
        const float x = tr.x, z = tr.z, s = tr.scale;
        const float sway = sinf(t * 1.4f + x * 0.35f + z * 0.21f) * 0.06f * s + joyX.load() * 0.05f;
        const Vec4 leaf = v4(tr.r, tr.g, tr.b);
        const Vec4 trunk = v4(0.62f, 0.47f, 0.3f);
        switch (tr.kind) {
        case 0: // COCONUT
            drawCylinder(x, 0.f, z, 0.30f * s, 3.1f * s, trunk);
            drawSphere(x + sway, 3.05f * s, z, 1.7f * s, leaf);
            drawSphere(x + 0.75f * s + sway, 2.85f * s, z + 0.2f * s, 1.3f * s, scale4(leaf, 0.9f));
            drawSphere(x - 0.7f * s + sway, 2.9f * s, z - 0.25f * s, 1.25f * s, leaf);
            break;
        case 1: // MANGO
            drawCylinder(x, 0.f, z, 0.42f * s, 1.7f * s, v4(0.55f, 0.4f, 0.26f));
            drawSphere(x + sway, 2.35f * s, z, 2.5f * s, leaf);
            drawSphere(x + 0.7f * s + sway, 2.0f * s, z + 0.35f * s, 1.7f * s, leaf);
            if (tr.hasMangoes) {
                drawSphere(x + 0.9f * s + sway, 2.05f * s, z + 0.7f * s, 0.3f * s, v4(0.98f, 0.75f, 0.2f));
                drawSphere(x - 0.5f * s + sway, 1.85f * s, z + 0.6f * s, 0.28f * s, v4(0.98f, 0.75f, 0.2f));
            }
            break;
        case 2: // NARRA
            drawCylinder(x, 0.f, z, 0.55f * s, 2.0f * s, v4(0.5f, 0.38f, 0.26f));
            drawSphere(x + sway, 2.9f * s, z, 3.2f * s, leaf);
            drawSphere(x + 1.05f * s + sway, 2.45f * s, z + 0.5f * s, 2.1f * s, leaf);
            drawSphere(x - 1.0f * s + sway, 2.5f * s, z - 0.45f * s, 2.2f * s, leaf);
            break;
        case 3: // BANANA
            drawCylinder(x, 0.f, z, 0.26f * s, 1.35f * s, v4(0.55f, 0.62f, 0.3f));
            drawBox(x + sway, 1.15f * s, z, 0.35f * s, 1.9f * s, 0.9f * s, 20.f, leaf);
            drawBox(x + sway, 1.15f * s, z, 0.35f * s, 1.9f * s, 0.9f * s, -35.f, leaf);
            drawBox(x + sway, 1.15f * s, z, 0.9f * s, 1.7f * s, 0.35f * s, 15.f, leaf);
            break;
        case 4: // BAMBOO
            for (int i = 0; i < 3; ++i) {
                float ox = (i - 1) * 0.42f * s;
                float oz = (i % 2) * 0.3f * s;
                float hh = (3.0f + i * 0.35f) * s;
                drawCylinder(x + ox + sway * 0.5f, 0.f, z + oz, 0.14f * s, hh, v4(0.35f, 0.62f, 0.3f));
                drawSphere(x + ox + sway, hh, z + oz, 0.95f * s, leaf);
            }
            break;
        case 5: // BUSH
            drawSphere(x + sway * 0.3f, 0.5f * s, z, 1.35f * s, leaf);
            drawSphere(x + 0.45f * s + sway * 0.3f, 0.42f * s, z + 0.2f * s, 1.0f * s, scale4(leaf, 0.95f));
            break;
        case 6: // FLOWER_POT
            drawCylinder(x, 0.f, z, 0.55f * s, 0.5f * s, v4(0.68f, 0.45f, 0.32f));
            drawSphere(x, 0.72f * s, z, 0.7f * s, leaf);
            drawSphere(x, 0.95f * s, z, 0.32f * s, v4(1.0f, 0.95f, 0.6f));
            break;
        default:
            break;
        }
    }

    void drawItem(const ItemDraw& it, float t) {
        switch (it.kind) {
        case 0: // MANGO
            drawSphere(it.x, 0.34f, it.z, 0.42f, v4(1.0f, 0.72f, 0.18f));
            drawBox(it.x, 0.5f, it.z, 0.16f, 0.06f, 0.16f, 20.f, v4(0.3f, 0.6f, 0.25f));
            break;
        case 1: // TRASH
            drawBox(it.x, 0.f, it.z, 0.55f, 0.4f, 0.55f, 15.f, v4(0.55f, 0.5f, 0.45f));
            drawSphere(it.x + 0.18f, 0.5f, it.z, 0.35f, v4(0.75f, 0.45f, 0.3f));
            break;
        case 2: { // FISH_SPOT
            float fx = it.x + sinf(t * 1.6f + it.z) * 0.45f;
            float fz = it.z + cosf(t * 1.3f + it.x) * 0.3f;
            drawSphere(fx, 0.1f, fz, 0.55f, v4(0.1f, 0.35f, 0.55f));
            drawGround(fx, 0.105f, fz, 0.9f, 0.5f, v4(0.75f, 0.93f, 0.98f));
            break;
        }
        default:
            break;
        }
    }

    void drawPlayerCharacter() {
        const Vec4 skin = rgb(frame.skin);
        const Vec4 top = rgb(frame.top);
        const Vec4 bottom = rgb(frame.bottom);
        const Vec4 hair = rgb(frame.hair);
        const Vec4 accent = rgb(frame.accent);
        float hop = 0.f;
        if (frame.playerHopTimer > 0.f) {
            hop = fabsf(sinf(frame.playerHopTimer * 9.f)) * 0.22f;
        }
        drawChibi(frame.playerX, 0.f, frame.playerZ, frame.playerFacing, frame.playerMoving > 0.5f,
                  frame.playerWalkCycle, 1.0f, skin, top, bottom, hair, accent, hop);
    }

    void drawPlayerHouse(float t) {
        const float x = frame.houseX;
        const float z = frame.houseZ;
        const float rot = frame.houseYawDeg;
        const float rad = rot * kDeg2Rad;
        const float cr = cosf(rad);
        const float sr = sinf(rad);
        const float s = frame.houseHalfW > 0.1f ? frame.houseHalfW / 2.15f : 1.0f;
        const float w = frame.houseHalfW;
        const float d = frame.houseHalfD;
        const int tier = (int)lroundf(frame.houseTier);

        // local (lx, lz) in house space -> world, matching matRotY
        auto WX = [&](float lx, float lz) { return x + cr * lx + sr * lz; };
        auto WZ = [&](float lx, float lz) { return z - sr * lx + cr * lz; };

        const Vec4 wall = v4(0.94f, 0.90f, 0.82f);
        const Vec4 roofCol = v4(0.72f, 0.33f, 0.27f);
        const Vec4 trim = v4(0.45f, 0.72f, 0.62f);
        const Vec4 wood = v4(0.6f, 0.44f, 0.28f);
        const Vec4 door = v4(0.47f, 0.33f, 0.22f);
        const Vec4 glass = v4(0.72f, 0.88f, 0.96f);

        // Main body + roof
        drawBox(x, 0.f, z, w * 2.f, 2.15f * s, d * 2.f, rot, wall);
        drawPyramid(x, 2.15f * s, z, w * 2.5f, 1.25f * s, d * 2.5f, rot, roofCol);
        // Door (front, +z local)
        drawBox(WX(0.f, d * 0.97f), 0.f, WZ(0.f, d * 0.97f), 0.95f * s, 1.55f * s, 0.1f * s, rot, door);
        // Front window
        drawBox(WX(-1.15f * s, d * 0.97f), 1.0f * s, WZ(-1.15f * s, d * 0.97f), 0.7f * s, 0.65f * s, 0.08f * s, rot, glass);

        if (tier >= 2) {
            // Mint base trim, awning and flower box
            drawBox(x, 0.f, z, w * 2.06f, 0.22f * s, d * 2.06f, rot, trim);
            drawBox(WX(0.f, d + 0.45f), 1.55f * s, WZ(0.f, d + 0.45f), w * 1.9f, 0.12f * s, 0.9f * s, rot, trim);
            drawBox(WX(0.f, d + 0.12f), 0.72f * s, WZ(0.f, d + 0.12f), 0.9f * s, 0.22f * s, 0.24f * s, rot, wood);
            for (int i = -1; i <= 1; ++i) {
                drawSphere(WX((float)i * 0.26f * s, d + 0.12f), 0.98f * s,
                           WZ((float)i * 0.26f * s, d + 0.12f), 0.2f * s, v4(0.95f, 0.45f, 0.6f));
            }
        }
        if (tier >= 3) {
            // Front veranda with pillars and extended roof
            drawBox(WX(0.f, d + 0.95f * s), 0.f, WZ(0.f, d + 0.95f * s), w * 2.0f, 0.26f * s, 1.8f * s, rot, wood);
            for (int i = -1; i <= 1; i += 2) {
                float lx = (float)i * w * 0.82f;
                drawCylinder(WX(lx, d + 1.55f * s), 0.26f * s, WZ(lx, d + 1.55f * s), 0.28f * s, 1.9f * s, trim);
            }
            drawBox(WX(0.f, d + 0.95f * s), 2.16f * s, WZ(0.f, d + 0.95f * s), w * 2.3f, 0.18f * s, 2.1f * s, rot, roofCol);
        }

        // Yard poste style (NONE=0, WOOD_LAMP=1, CAPIZ_POST=2, SOLAR_MODERN=3)
        const int poste = (int)lroundf(frame.housePosteStyle);
        if (poste != 0) {
            const float px = WX(-1.9f * s, d + 0.6f);
            const float pz = WZ(-1.9f * s, d + 0.6f);
            switch (poste) {
            case 1:
                drawCylinder(px, 0.f, pz, 0.18f, 2.35f, wood);
                drawSphere(px, 2.55f, pz, 0.42f, v4(1.0f, 0.9f, 0.55f));
                break;
            case 2:
                drawCylinder(px, 0.f, pz, 0.24f, 2.15f, v4(0.55f, 0.4f, 0.26f));
                drawBox(px, 2.15f, pz, 0.62f, 0.62f, 0.62f, rot, v4(0.98f, 0.93f, 0.82f));
                drawSphere(px, 2.46f, pz, 0.3f, v4(1.0f, 0.9f, 0.6f));
                break;
            case 3:
                drawCylinder(px, 0.f, pz, 0.16f, 2.6f, v4(0.2f, 0.22f, 0.26f));
                drawBox(px, 2.6f, pz, 0.75f, 0.08f, 0.5f, rot, v4(0.12f, 0.22f, 0.5f));
                drawSphere(px, 2.55f, pz, 0.26f, v4(1.0f, 0.95f, 0.75f));
                break;
            default:
                break;
            }
        }

        // Pulsing placement preview when house edit mode is active
        if (frame.houseEditMode > 0.5f) {
            float pulse = 0.55f + 0.45f * sinf(t * 5.f);
            drawGroundRot(x, 0.07f, z, w * 2.4f, d * 2.4f, rot, v4(0.35f, 0.95f, 0.55f));
            drawGroundRot(x, 0.09f, z, w * 2.1f * pulse + 0.5f, d * 2.1f * pulse + 0.5f, rot, v4(0.75f, 1.0f, 0.8f));
        }
    }

    // -----------------------------------------------------------------------
    // Phase scenes
    // -----------------------------------------------------------------------

    void drawPlayScene() {
        const float t = frame.elapsedTime;
        const bool play = (frame.phase == kPhasePlay || frame.phase == kPhaseTransition);
        drawMesh(kMeshTerrain, matIdentity(), v4(1.f, 1.f, 1.f));

        // Sea + animated ripple strips
        const Vec4 water = rgb(frame.water);
        drawGround(0.f, 0.09f, 16.6f, 92.f, 8.2f, water);
        drawGround(0.f, 0.095f, 18.9f, 92.f, 3.0f, rgb(frame.waterDeep));
        for (int i = 0; i < 7; ++i) {
            float rx = -38.f + i * 12.5f + sinf(t * 0.8f + i) * 1.2f;
            drawGround(rx, 0.10f, 14.6f + (float)(i % 2) * 3.6f, 3.2f, 0.35f,
                       v4(water.x * 0.8f + 0.2f, water.y * 0.8f + 0.2f, water.z * 0.8f + 0.2f));
        }

        // Road + yellow dashes
        const Vec4 asphalt = v4(0.33f, 0.36f, 0.42f);
        drawGround(0.f, 0.04f, world.roadZ, 94.f, 6.2f, asphalt);
        for (int i = -11; i <= 11; ++i) {
            drawGround((float)i * 4.0f, 0.05f, world.roadZ, 1.9f, 0.22f, v4(0.96f, 0.84f, 0.4f));
        }

        // Plaza disc
        drawCylinder(0.f, 0.f, world.plazaZ, 13.0f, 0.12f, v4(0.88f, 0.82f, 0.74f));
        drawCylinder(0.f, 0.12f, world.plazaZ, 7.0f, 0.03f, v4(0.84f, 0.78f, 0.68f));

        // Buildings and trees from synced world
        for (const BuildingDraw& b : world.buildings) drawBuilding(b, t);
        for (const TreeDraw& tr : world.trees) drawTree(tr, t);

        if (play) {
            for (const ItemDraw& it : frame.items) {
                if (it.active) drawItem(it, t);
            }
            drawPlayerHouse(t);
            for (const NpcDraw& n : frame.npcs) {
                if (n.hidden > 0.5f) continue;
                drawChibi(n.x, 0.f, n.z, n.facingDeg * kDeg2Rad, n.moving > 0.5f, n.walkCycle, 1.0f,
                          v4(0.80f, 0.58f, 0.42f), v4(n.r, n.g, n.b), v4(0.2f, 0.22f, 0.32f),
                          v4(0.12f, 0.09f, 0.08f), v4(0.96f, 0.82f, 0.32f), 0.f);
            }
            for (const JeepDraw& j : frame.jeeps) {
                drawJeep(j.x, j.z, 0.f, v4(j.r, j.g, j.b), v4(j.ar, j.ag, j.ab), v4(0.95f, 0.93f, 0.85f), 1.0f);
            }
            for (const VehicleDraw& v : frame.vehicles) {
                if (v.isTricycle) {
                    drawTricycle(v, t);
                } else {
                    drawJeep(v.x, v.z, 0.f, v4(v.pr, v.pg, v.pb), v4(v.ar, v.ag, v.ab), v4(v.rr, v.rg, v.rb), 0.92f + (v.speed > 2.f ? 0.06f : 0.f));
                }
            }
            drawPlayerCharacter();
        }
    }

    void drawIntroScene() {
        const float t = frame.elapsedTime;
        // Rolling green ground and road
        drawGround(0.f, 0.f, -4.f, 84.f, 64.f, rgb(frame.grass));
        drawGround(0.f, 0.03f, -2.4f, 84.f, 4.4f, v4(0.33f, 0.36f, 0.42f));
        for (int i = -12; i <= 12; ++i) {
            drawGround((float)i * 3.5f, 0.045f, -2.4f, 1.7f, 0.2f, v4(0.96f, 0.84f, 0.4f));
        }
        // Backdrop hills
        drawSphere(-16.f, -1.5f, -17.f, 22.f, rgb(frame.grassAlt));
        drawSphere(2.f, -1.0f, -20.f, 26.f, scale4(rgb(frame.grass), 0.92f));
        drawSphere(20.f, -1.8f, -16.f, 20.f, rgb(frame.grassAlt));
        // Passing jeepney on the road
        float jx = -20.f + fmodf(t * 5.0f, 40.f);
        drawJeep(jx, -2.4f, 0.f, v4(0.06f, 0.65f, 0.65f), v4(0.98f, 0.75f, 0.14f), v4(0.98f, 0.9f, 0.55f), 1.3f);
        // Drifting clouds
        for (int i = 0; i < 4; ++i) {
            float cx = -24.f + i * 14.f + fmodf(t * (0.7f + 0.1f * (float)(i % 2)), 10.f);
            float cy = 7.6f + (float)(i % 2) * 1.1f;
            drawSphere(cx, cy, -22.f, 4.4f, v4(1.f, 1.f, 1.f));
            drawSphere(cx + 1.7f, cy + 0.3f, -22.f, 3.1f, v4(1.f, 1.f, 1.f));
        }
    }

    void drawCreatorScene() {
        drawGround(0.f, 0.f, 0.f, 64.f, 64.f, rgb(frame.grass));
        drawCylinder(0.f, 0.f, 0.f, 3.4f, 0.32f, v4(0.93f, 0.88f, 0.8f));
        drawCylinder(0.f, 0.32f, 0.f, 2.8f, 0.06f, v4(0.85f, 0.78f, 0.68f));
        // A few decorative plants around the turntable
        for (int i = 0; i < 7; ++i) {
            float a = (float)i * (360.f / 7.f) * kDeg2Rad + 0.3f;
            float px = cosf(a) * (5.5f + (float)(i % 2));
            float pz = sinf(a) * 3.2f - 1.2f;
            drawSphere(px, 0.35f, pz, 0.9f, rgb(frame.grassAlt));
            if (i % 3 == 0) drawSphere(px, 1.0f, pz, 0.7f, v4(0.35f, 0.62f, 0.32f));
        }
        drawChibi(0.f, 0.38f, 0.f, frame.creatorYaw, false, 0.f, 1.05f,
                  rgb(frame.skin), rgb(frame.top), rgb(frame.bottom), rgb(frame.hair), rgb(frame.accent), 0.f);
    }

    void drawHouseInteriorScene() {
        const float t = frame.elapsedTime;
        const Vec4 wood = v4(0.78f, 0.62f, 0.43f);
        const Vec4 darkWood = v4(0.42f, 0.32f, 0.24f);
        const Vec4 wall = v4(0.93f, 0.89f, 0.8f);
        // Floor and rugs
        drawGround(0.f, 0.f, 0.f, 12.8f, 8.8f, v4(0.58f, 0.42f, 0.28f));
        drawGround(0.f, 0.01f, 0.f, 4.6f, 3.2f, v4(0.86f, 0.72f, 0.54f));
        drawGround(0.f, 0.015f, 0.f, 4.2f, 2.8f, v4(0.78f, 0.6f, 0.42f));
        // Cutaway walls (back, left, right)
        drawBox(0.f, 0.f, -4.25f, 12.8f, 3.6f, 0.35f, 0.f, wall);
        drawBox(-6.225f, 0.f, 0.f, 0.35f, 3.6f, 8.8f, 0.f, scale4(wall, 0.97f));
        drawBox(6.225f, 0.f, 0.f, 0.35f, 3.6f, 8.8f, 0.f, scale4(wall, 0.97f));
        drawBox(0.f, 0.f, -4.05f, 12.4f, 0.9f, 0.08f, 0.f, v4(0.72f, 0.56f, 0.38f));
        // Window on back wall
        drawBox(-3.4f, 1.4f, -4.06f, 1.7f, 1.35f, 0.06f, 0.f, v4(0.72f, 0.88f, 0.95f));
        drawBox(-3.4f, 2.75f, -4.04f, 2.0f, 0.12f, 0.12f, 0.f, wood);
        drawBox(-3.4f, 1.35f, -4.04f, 2.0f, 0.1f, 0.12f, 0.f, wood);
        drawBox(-3.4f, 2.05f, -4.04f, 0.1f, 1.35f, 0.12f, 0.f, wood);
        // Bed
        drawBox(-4.6f, 0.f, -2.1f, 2.3f, 0.45f, 3.2f, 0.f, wood);
        drawBox(-4.6f, 0.45f, -2.05f, 2.1f, 0.28f, 3.0f, 0.f, v4(0.86f, 0.92f, 0.97f));
        drawBox(-4.6f, 0.73f, -3.2f, 1.5f, 0.18f, 0.62f, 0.f, v4(1.f, 1.f, 1.f));
        drawBox(-4.6f, 0.73f, -1.3f, 2.1f, 0.1f, 1.9f, 0.f, v4(0.55f, 0.72f, 0.86f));
        // Side table + lamp
        drawBox(-5.6f, 0.f, -0.2f, 0.8f, 0.7f, 0.8f, 0.f, wood);
        drawCylinder(-5.6f, 0.7f, -0.2f, 0.16f, 0.5f, darkWood);
        drawSphere(-5.6f, 1.35f, -0.2f, 0.45f, v4(1.0f, 0.9f, 0.55f));
        // Dining table and stools
        drawBox(2.7f, 0.65f, -1.7f, 1.3f, 0.12f, 2.1f, 0.f, wood);
        drawBox(2.7f, 0.f, -2.6f, 0.9f, 0.65f, 0.9f, 0.f, darkWood);
        drawBox(2.7f, 0.f, -0.8f, 0.9f, 0.65f, 0.9f, 0.f, darkWood);
        drawBox(3.75f, 0.f, -1.7f, 0.6f, 0.55f, 0.6f, 0.f, darkWood);
        drawBox(1.65f, 0.f, -1.7f, 0.6f, 0.55f, 0.6f, 0.f, darkWood);
        // Shelf / TV on left wall
        drawBox(-5.95f, 1.1f, 1.9f, 0.3f, 1.5f, 1.9f, 0.f, darkWood);
        drawBox(-5.78f, 1.35f, 1.9f, 0.08f, 0.95f, 1.5f, 0.f, v4(0.16f, 0.2f, 0.28f));
        // Exit mat + doorway lintel
        drawBox(1.9f, 0.f, 3.7f, 1.5f, 0.06f, 0.8f, 0.f, v4(0.42f, 0.7f, 0.48f));
        drawCylinder(1.9f, 3.0f, 4.25f, 2.6f, 0.3f, v4(0.3f, 0.25f, 0.18f));
        // Player + Miguel
        drawChibi(frame.playerX, 0.f, frame.playerZ, frame.playerFacing, frame.playerMoving > 0.5f,
                  frame.playerWalkCycle, 1.0f, rgb(frame.skin), rgb(frame.top), rgb(frame.bottom),
                  rgb(frame.hair), rgb(frame.accent), 0.f);
        drawChibi(0.65f, 0.f, 0.85f, 180.f * kDeg2Rad, false, 0.f, 1.0f,
                  v4(0.80f, 0.58f, 0.42f), v4(0.2f, 0.62f, 0.72f), v4(0.14f, 0.18f, 0.28f),
                  v4(0.1f, 0.08f, 0.07f), v4(0.96f, 0.82f, 0.32f), 0.f);
        (void)t;
    }

    void drawTownPlazaScene() {
        const Vec4 grass = rgb(frame.grass);
        const Vec4 cobble = v4(0.90f, 0.83f, 0.72f);
        const Vec4 brick = v4(0.80f, 0.48f, 0.38f);
        drawGround(0.f, 0.f, 0.f, 72.f, 62.f, grass);
        // Plaza slabs
        drawCylinder(0.f, 0.f, 0.f, 19.f, 0.15f, cobble);
        drawCylinder(0.f, 0.15f, 0.f, 11.f, 0.04f, v4(0.86f, 0.78f, 0.66f));
        // Radial brick paths to the 4 gates
        for (int i = 0; i < 4; ++i) {
            float angDeg = (float)i * 90.f;
            float a = angDeg * kDeg2Rad;
            float dx = cosf(a), dz = sinf(a);
            for (int j = 0; j < 6; ++j) {
                float r = 3.4f + (float)j * 0.95f;
                drawGroundRot(dx * r, 0.16f, dz * r, 1.6f, 2.4f, -angDeg, brick);
            }
        }
        // Rizal-style monument
        drawCylinder(0.f, 0.15f, 0.f, 5.6f, 0.28f, v4(0.82f, 0.8f, 0.76f));
        drawCylinder(0.f, 0.43f, 0.f, 3.0f, 1.3f, v4(0.87f, 0.85f, 0.8f));
        drawBox(0.f, 1.73f, 0.f, 1.5f, 0.5f, 1.5f, 0.f, v4(0.8f, 0.78f, 0.74f));
        drawCylinder(0.f, 2.23f, 0.f, 0.55f, 1.5f, v4(0.24f, 0.26f, 0.3f));
        drawSphere(0.f, 3.95f, 0.f, 0.52f, v4(0.24f, 0.26f, 0.3f));
        // Flagpole
        drawCylinder(2.4f, 0.43f, -1.7f, 0.09f, 4.4f, v4(0.78f, 0.76f, 0.72f));
        drawBox(2.75f, 4.35f, -1.7f, 0.7f, 0.45f, 0.05f, 0.f, v4(0.2f, 0.4f, 0.85f));
        // Flower planters
        for (int i = 0; i < 6; ++i) {
            float a = (float)i * 60.f * kDeg2Rad + 0.4f;
            float px = cosf(a) * 2.9f;
            float pz = sinf(a) * 2.9f;
            drawSphere(px, 0.55f, pz, 0.8f, v4(0.35f, 0.65f, 0.32f));
            drawSphere(px, 0.85f, pz, 0.34f, v4(1.0f, 0.9f, 0.55f));
        }
        // Gate arches: Mall (-8.7, 0), Gilid (0, -6.7), Ukay (8.7, 0), Paradahan (0, 6.7)
        const Vec4 mallCol = v4(0.85f, 0.55f, 0.4f);
        drawBox(-9.3f, 0.15f, 0.f, 0.5f, 2.8f, 0.5f, 0.f, mallCol);
        drawBox(-8.1f, 0.15f, 0.f, 0.5f, 2.8f, 0.5f, 0.f, mallCol);
        drawBox(-8.7f, 2.95f, 0.f, 1.9f, 0.5f, 0.6f, 0.f, mallCol);

        const Vec4 gilidCol = v4(0.45f, 0.68f, 0.55f);
        drawBox(0.f, 0.15f, -7.3f, 0.5f, 2.8f, 0.5f, 0.f, gilidCol);
        drawBox(0.f, 0.15f, -6.1f, 0.5f, 2.8f, 0.5f, 0.f, gilidCol);
        drawBox(0.f, 2.95f, -6.7f, 0.6f, 0.5f, 1.9f, 0.f, gilidCol);

        const Vec4 ukayCol = v4(0.72f, 0.62f, 0.85f);
        drawBox(9.3f, 0.15f, 0.f, 0.5f, 2.8f, 0.5f, 0.f, ukayCol);
        drawBox(8.1f, 0.15f, 0.f, 0.5f, 2.8f, 0.5f, 0.f, ukayCol);
        drawBox(8.7f, 2.95f, 0.f, 1.9f, 0.5f, 0.6f, 0.f, ukayCol);

        const Vec4 paraCol = v4(0.85f, 0.68f, 0.32f);
        drawBox(0.f, 0.15f, 7.3f, 0.5f, 2.6f, 0.5f, 0.f, paraCol);
        drawBox(0.f, 0.15f, 6.1f, 0.5f, 2.6f, 0.5f, 0.f, paraCol);
        drawBox(0.f, 2.75f, 6.7f, 0.6f, 0.5f, 1.9f, 0.f, paraCol);

        // Town NPCs: Aling Rosa (-3.8, 2.85) and Mang Berting (4.0, -2.55)
        drawChibi(-3.8f, 0.15f, 2.85f, 0.f, false, 0.f, 1.0f,
                  v4(0.82f, 0.6f, 0.44f), v4(0.85f, 0.45f, 0.6f), v4(0.3f, 0.25f, 0.4f),
                  v4(0.12f, 0.09f, 0.08f), v4(0.96f, 0.85f, 0.4f), 0.f);
        drawChibi(4.0f, 0.15f, -2.55f, 180.f * kDeg2Rad, false, 0.f, 1.0f,
                  v4(0.74f, 0.52f, 0.36f), v4(0.3f, 0.55f, 0.75f), v4(0.22f, 0.22f, 0.26f),
                  v4(0.55f, 0.55f, 0.55f), v4(0.95f, 0.8f, 0.35f), 0.f);
        // Player
        drawChibi(frame.playerX, 0.15f, frame.playerZ, frame.playerFacing, frame.playerMoving > 0.5f,
                  frame.playerWalkCycle, 1.0f, rgb(frame.skin), rgb(frame.top), rgb(frame.bottom),
                  rgb(frame.hair), rgb(frame.accent), 0.f);
    }

    void drawTownSpokeScene() {
        drawGround(0.f, 0.f, 0.f, 64.f, 64.f, rgb(frame.grass));
    }
