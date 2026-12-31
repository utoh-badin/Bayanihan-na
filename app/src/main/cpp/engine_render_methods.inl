    // -----------------------------------------------------------------------
    // Render loop
    // -----------------------------------------------------------------------

    void renderThreadMain() {
        if (!initVulkan()) {
            LOGE("Vulkan initialization failed; native renderer disabled for this surface");
            cleanupAll();
            return;
        }
        LOGI("Vulkan engine render thread running");
        auto prevTime = std::chrono::steady_clock::now();
        float emaMs = 16.6f;
        while (!stopRequested.load()) {
            if (swapchainDirty.exchange(false)) {
                if (!recreateSwapchain()) {
                    if (stopRequested.load()) break;
                    // Retry instead of spinning hot on an invalid surface
                    swapchainDirty.store(true);
                    std::this_thread::sleep_for(std::chrono::milliseconds(80));
                    continue;
                }
            }
            if (swapchain == VK_NULL_HANDLE || pipeline == VK_NULL_HANDLE) {
                swapchainDirty.store(true);
                std::this_thread::sleep_for(std::chrono::milliseconds(80));
                continue;
            }
            drawOneFrame();
            auto now = std::chrono::steady_clock::now();
            float dtMs = std::chrono::duration<float, std::milli>(now - prevTime).count();
            prevTime = now;
            if (dtMs > 0.01f && dtMs < 250.f) {
                emaMs = emaMs * 0.9f + dtMs * 0.1f;
            }
            metricFrameMs.store(emaMs);
            metricFps.store(1000.f / std::max(emaMs, 0.01f));
        }
        if (device != VK_NULL_HANDLE) {
            vkDeviceWaitIdle(device);
        }
        cleanupAll();
        LOGI("Vulkan engine stopped");
    }

    void drawOneFrame() {
        if (device == VK_NULL_HANDLE || swapchain == VK_NULL_HANDLE || pipeline == VK_NULL_HANDLE) return;

        {
            std::lock_guard<std::mutex> lock(stateMutex);
            if (worldDirty.exchange(false)) {
                parseWorld(pendingWorld, world);
                terrainDirty = true;
            }
            if (frameDirty.exchange(false)) {
                parseFrame(pendingFrame, frame);
            }
        }
        // Bounded waits keep stop() responsive if the surface goes away mid-frame.
        if (frameInFlight) {
            VkResult fenceRes = vkWaitForFences(device, 1, &inFlightFence, VK_TRUE, 1000000000ULL);
            if (fenceRes == VK_TIMEOUT) return;
            if (fenceRes != VK_SUCCESS) {
                swapchainDirty.store(true);
                return;
            }
            frameInFlight = false;
        }

        // The previous frame's fence has signaled, so nothing on the GPU still reads the
        // terrain vertex buffer and it is safe to destroy/re-upload it.
        if (terrainDirty) {
            rebuildTerrain();
            terrainDirty = false;
        }

        uint32_t imageIndex = 0;
        VkResult acq = vkAcquireNextImageKHR(device, swapchain, 1000000000ULL, imageAvailable, VK_NULL_HANDLE, &imageIndex);
        if (acq == VK_TIMEOUT) return;
        if (acq == VK_ERROR_OUT_OF_DATE_KHR || acq == VK_ERROR_SURFACE_LOST_KHR) {
            swapchainDirty.store(true);
            return;
        }
        if (acq != VK_SUCCESS && acq != VK_SUBOPTIMAL_KHR) {
            LOGW("vkAcquireNextImageKHR returned %d", (int)acq);
            std::this_thread::sleep_for(std::chrono::milliseconds(4));
            return;
        }
        if (imageIndex >= framebuffers.size()) {
            swapchainDirty.store(true);
            return;
        }

        vkResetFences(device, 1, &inFlightFence);

        updateUbo();
        if (!recordCommands(imageIndex)) {
            // Recreate swapchain + sync objects on the next iteration so the acquired
            // image and the pending imageAvailable signal are not reused in a bad state.
            swapchainDirty.store(true);
            std::this_thread::sleep_for(std::chrono::milliseconds(4));
            return;
        }

        VkPipelineStageFlags waitStage = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT;
        VkSubmitInfo si{};
        si.sType = VK_STRUCTURE_TYPE_SUBMIT_INFO;
        si.waitSemaphoreCount = 1;
        si.pWaitSemaphores = &imageAvailable;
        si.pWaitDstStageMask = &waitStage;
        si.commandBufferCount = 1;
        si.pCommandBuffers = &commandBuffer;
        si.signalSemaphoreCount = 1;
        si.pSignalSemaphores = &renderFinished[imageIndex];
        VkResult submitResult = vkQueueSubmit(queue, 1, &si, inFlightFence);
        if (submitResult != VK_SUCCESS) {
            LOGW("vkQueueSubmit failed (%d)", (int)submitResult);
            swapchainDirty.store(true);
            return;
        }
        frameInFlight = true;

        VkSwapchainKHR sc = swapchain;
        VkPresentInfoKHR pi{};
        pi.sType = VK_STRUCTURE_TYPE_PRESENT_INFO_KHR;
        pi.waitSemaphoreCount = 1;
        pi.pWaitSemaphores = &renderFinished[imageIndex];
        pi.swapchainCount = 1;
        pi.pSwapchains = &sc;
        pi.pImageIndices = &imageIndex;
        VkResult presentResult = vkQueuePresentKHR(queue, &pi);
        if (presentResult == VK_ERROR_OUT_OF_DATE_KHR || presentResult == VK_SUBOPTIMAL_KHR ||
            presentResult == VK_ERROR_SURFACE_LOST_KHR || acq == VK_SUBOPTIMAL_KHR) {
            swapchainDirty.store(true);
        } else if (presentResult != VK_SUCCESS) {
            LOGW("vkQueuePresentKHR failed (%d)", (int)presentResult);
            swapchainDirty.store(true);
        } else if (!loggedFirstPresent) {
            loggedFirstPresent = true;
            LOGI("First frame presented (image %u, phase %d, drawCalls %d)", imageIndex, frame.phase, drawCallsThisFrame);
        }
    }

    void updateUbo() {
        if (!uboMapped) return;
        CameraData cam = computeCamera(frame, swapchainExtent.width, swapchainExtent.height);
        SceneUbo ubo{};
        std::memcpy(ubo.viewProj, cam.vp.m, sizeof(ubo.viewProj));

        const Vec3 sun = normalize3(v3(0.42f, 0.82f, 0.38f));
        ubo.sunDir[0] = sun.x;
        ubo.sunDir[1] = sun.y;
        ubo.sunDir[2] = sun.z;
        ubo.sunDir[3] = 0.f;

        const float mist[3] = {0.84f, 0.93f, 0.95f};
        for (int i = 0; i < 3; ++i) {
            ubo.fogColor[i] = frame.sky[i] + (mist[i] - frame.sky[i]) * 0.34f;
            ubo.skyAmbient[i] = std::min(1.f, frame.sky[i] * 0.62f + 0.30f);
            ubo.groundAmbient[i] = 0.26f + frame.grass[i] * 0.22f;
        }
        ubo.fogColor[3] = 0.016f;
        ubo.sunColor[0] = 1.0f;
        ubo.sunColor[1] = 0.96f;
        ubo.sunColor[2] = 0.88f;
        ubo.sunColor[3] = 0.f;

        ubo.cameraPos[0] = cam.eye.x;
        ubo.cameraPos[1] = cam.eye.y;
        ubo.cameraPos[2] = cam.eye.z;
        ubo.cameraPos[3] = 1.f;

        const float aspect = (float)swapchainExtent.width / (float)std::max(1u, swapchainExtent.height);
        ubo.params[0] = frame.elapsedTime;
        ubo.params[1] = aspect;
        ubo.params[2] = 0.f;
        ubo.params[3] = 0.f;

        std::memcpy(uboMapped, &ubo, sizeof(ubo));
    }

    bool recordCommands(uint32_t imageIndex) {
        VkCommandBuffer cmd = commandBuffer;
        VkResult resetRes = vkResetCommandBuffer(cmd, 0);
        if (resetRes != VK_SUCCESS) {
            LOGW("vkResetCommandBuffer failed (%d)", (int)resetRes);
            return false;
        }
        VkCommandBufferBeginInfo bi{};
        bi.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_BEGIN_INFO;
        bi.flags = VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT;
        VkResult beginRes = vkBeginCommandBuffer(cmd, &bi);
        if (beginRes != VK_SUCCESS) {
            LOGW("vkBeginCommandBuffer failed (%d)", (int)beginRes);
            return false;
        }

        VkClearValue clears[2];
        clears[0].color.float32[0] = frame.sky[0];
        clears[0].color.float32[1] = frame.sky[1];
        clears[0].color.float32[2] = frame.sky[2];
        clears[0].color.float32[3] = 1.0f;
        clears[1].depthStencil.depth = 1.0f;
        clears[1].depthStencil.stencil = 0;

        VkRenderPassBeginInfo rpbi{};
        rpbi.sType = VK_STRUCTURE_TYPE_RENDER_PASS_BEGIN_INFO;
        rpbi.renderPass = renderPass;
        rpbi.framebuffer = framebuffers[imageIndex];
        rpbi.renderArea.offset = {0, 0};
        rpbi.renderArea.extent = swapchainExtent;
        rpbi.clearValueCount = 2;
        rpbi.pClearValues = clears;
        vkCmdBeginRenderPass(cmd, &rpbi, VK_SUBPASS_CONTENTS_INLINE);

        VkViewport viewport{};
        viewport.x = 0.f;
        viewport.y = 0.f;
        viewport.width = (float)swapchainExtent.width;
        viewport.height = (float)swapchainExtent.height;
        viewport.minDepth = 0.f;
        viewport.maxDepth = 1.f;
        vkCmdSetViewport(cmd, 0, 1, &viewport);
        VkRect2D scissor{};
        scissor.offset = {0, 0};
        scissor.extent = swapchainExtent;
        vkCmdSetScissor(cmd, 0, 1, &scissor);

        vkCmdBindPipeline(cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline);
        vkCmdBindDescriptorSets(cmd, VK_PIPELINE_BIND_POINT_GRAPHICS, pipelineLayout, 0, 1, &descriptorSet, 0, nullptr);

        currentCmd = cmd;
        boundMesh = -1;
        drawCallsThisFrame = 0;

        switch (frame.phase) {
        case kPhaseIntro:
            drawIntroScene();
            break;
        case kPhaseCreator:
            drawCreatorScene();
            break;
        case kPhaseHouseInterior:
            drawHouseInteriorScene();
            break;
        case kPhaseTownPlaza:
            drawTownPlazaScene();
            break;
        case kPhaseTownSpoke:
            drawTownSpokeScene();
            break;
        case kPhasePlay:
        case kPhaseTransition:
        default:
            drawPlayScene();
            break;
        }
        metricDrawCalls.store((float)drawCallsThisFrame);

        vkCmdEndRenderPass(cmd);
        VkResult endRes = vkEndCommandBuffer(cmd);
        if (endRes != VK_SUCCESS) {
            LOGW("vkEndCommandBuffer failed (%d)", (int)endRes);
            return false;
        }
        return true;
    }

    // -----------------------------------------------------------------------
    // Draw primitives
    // -----------------------------------------------------------------------

    void bindMesh(int id) {
        if (id == boundMesh) return;
        Mesh& m = meshes[id];
        if (m.buffer == VK_NULL_HANDLE) return;
        VkDeviceSize off = 0;
        vkCmdBindVertexBuffers(currentCmd, 0, 1, &m.buffer, &off);
        boundMesh = id;
    }

    void drawMesh(int id, const Mat4& model, const Vec4& tint) {
        Mesh& m = meshes[id];
        if (m.buffer == VK_NULL_HANDLE || m.count == 0) return;
        bindMesh(id);
        PushConstants pc;
        std::memcpy(pc.model, model.m, sizeof(pc.model));
        pc.tint[0] = tint.x;
        pc.tint[1] = tint.y;
        pc.tint[2] = tint.z;
        pc.tint[3] = tint.w;
        vkCmdPushConstants(currentCmd, pipelineLayout, VK_SHADER_STAGE_VERTEX_BIT, 0, sizeof(PushConstants), &pc);
        vkCmdDraw(currentCmd, m.count, 1, 0, 0);
        ++drawCallsThisFrame;
    }

    void drawBox(float cx, float baseY, float cz, float sx, float sy, float sz, float rotYDeg, const Vec4& c) {
        if (sx <= 0.f || sy <= 0.f || sz <= 0.f) return;
        Mat4 model = matMul(matTranslate(cx, baseY, cz), matMul(matRotY(rotYDeg), matScale(sx, sy, sz)));
        drawMesh(kMeshCube, model, c);
    }

    void drawPyramid(float cx, float baseY, float cz, float sx, float sy, float sz, float rotYDeg, const Vec4& c) {
        Mat4 model = matMul(matTranslate(cx, baseY, cz), matMul(matRotY(rotYDeg), matScale(sx, sy, sz)));
        drawMesh(kMeshPyramid, model, c);
    }

    void drawSphere(float cx, float cy, float cz, float diameter, const Vec4& c) {
        Mat4 model = matMul(matTranslate(cx, cy, cz), matScale(diameter, diameter, diameter));
        drawMesh(kMeshSphere, model, c);
    }

    void drawCylinder(float cx, float baseY, float cz, float diameter, float height, const Vec4& c) {
        Mat4 model = matMul(matTranslate(cx, baseY, cz), matScale(diameter, height, diameter));
        drawMesh(kMeshCylinder, model, c);
    }

    void drawGround(float cx, float y, float cz, float sx, float sz, const Vec4& c) {
        Mat4 model = matMul(matTranslate(cx, y, cz), matScale(sx, 1.f, sz));
        drawMesh(kMeshPlane, model, c);
    }

    void drawGroundRot(float cx, float y, float cz, float sx, float sz, float rotYDeg, const Vec4& c) {
        Mat4 model = matMul(matTranslate(cx, y, cz), matMul(matRotY(rotYDeg), matScale(sx, 1.f, sz)));
        drawMesh(kMeshPlane, model, c);
    }
