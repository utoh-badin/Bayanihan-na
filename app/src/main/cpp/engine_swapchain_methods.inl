    // -----------------------------------------------------------------------
    // Swapchain
    // -----------------------------------------------------------------------

    bool createSwapchainResources() {
        VkSurfaceCapabilitiesKHR caps{};
        if (vkGetPhysicalDeviceSurfaceCapabilitiesKHR(physicalDevice, surface, &caps) != VK_SUCCESS) {
            LOGE("vkGetPhysicalDeviceSurfaceCapabilitiesKHR failed");
            return false;
        }

        VkExtent2D extent = caps.currentExtent;
        if (extent.width == 0xFFFFFFFFu || extent.width == 0 || extent.height == 0) {
            uint32_t w = (uint32_t)std::max(1, pendingWidth.load());
            uint32_t h = (uint32_t)std::max(1, pendingHeight.load());
            extent.width = std::min(std::max(w, caps.minImageExtent.width), caps.maxImageExtent.width);
            extent.height = std::min(std::max(h, caps.minImageExtent.height), caps.maxImageExtent.height);
        }
        if (extent.width == 0 || extent.height == 0) {
            LOGW("Swapchain extent is zero, deferring creation");
            return false;
        }
        swapchainExtent = extent;

        // Surface format
        uint32_t formatCount = 0;
        if (vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface, &formatCount, nullptr) != VK_SUCCESS || formatCount == 0) {
            LOGE("No surface formats");
            return false;
        }
        std::vector<VkSurfaceFormatKHR> formats(formatCount);
        vkGetPhysicalDeviceSurfaceFormatsKHR(physicalDevice, surface, &formatCount, formats.data());
        VkSurfaceFormatKHR chosen = formats[0];
        auto pickFormat = [&](VkFormat want) -> bool {
            for (const auto& f : formats) {
                if (f.format == want && f.colorSpace == VK_COLOR_SPACE_SRGB_NONLINEAR_KHR) {
                    chosen = f;
                    return true;
                }
            }
            for (const auto& f : formats) {
                if (f.format == want) {
                    chosen = f;
                    return true;
                }
            }
            return false;
        };
        if (!pickFormat(VK_FORMAT_B8G8R8A8_UNORM)) {
            if (!pickFormat(VK_FORMAT_R8G8B8A8_UNORM)) {
                chosen = formats[0];
                if (chosen.format == VK_FORMAT_UNDEFINED) {
                    chosen.format = VK_FORMAT_B8G8R8A8_UNORM;
                }
            }
        }
        swapchainFormat = chosen.format;

        // Present mode: FIFO is always available and matches mobile vsync.
        uint32_t pmCount = 0;
        vkGetPhysicalDeviceSurfacePresentModesKHR(physicalDevice, surface, &pmCount, nullptr);
        VkPresentModeKHR presentMode = VK_PRESENT_MODE_FIFO_KHR;
        if (pmCount > 0) {
            std::vector<VkPresentModeKHR> modes(pmCount);
            vkGetPhysicalDeviceSurfacePresentModesKHR(physicalDevice, surface, &pmCount, modes.data());
            bool hasFifo = false;
            for (VkPresentModeKHR m : modes) {
                if (m == VK_PRESENT_MODE_FIFO_KHR) {
                    hasFifo = true;
                    break;
                }
            }
            if (!hasFifo) presentMode = modes[0];
        }

        uint32_t imageCount = caps.minImageCount + 1;
        if (caps.maxImageCount > 0 && imageCount > caps.maxImageCount) {
            imageCount = caps.maxImageCount;
        }

        VkCompositeAlphaFlagBitsKHR composite = VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR;
        if (!(caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_OPAQUE_BIT_KHR)) {
            if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR) {
                composite = VK_COMPOSITE_ALPHA_INHERIT_BIT_KHR;
            } else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR) {
                composite = VK_COMPOSITE_ALPHA_PRE_MULTIPLIED_BIT_KHR;
            } else if (caps.supportedCompositeAlpha & VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR) {
                composite = VK_COMPOSITE_ALPHA_POST_MULTIPLIED_BIT_KHR;
            }
        }

        VkSwapchainCreateInfoKHR sci{};
        sci.sType = VK_STRUCTURE_TYPE_SWAPCHAIN_CREATE_INFO_KHR;
        sci.surface = surface;
        sci.minImageCount = imageCount;
        sci.imageFormat = chosen.format;
        sci.imageColorSpace = chosen.colorSpace;
        sci.imageExtent = extent;
        sci.imageArrayLayers = 1;
        sci.imageUsage = VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT;
        sci.imageSharingMode = VK_SHARING_MODE_EXCLUSIVE;
        sci.preTransform = caps.currentTransform;
        sci.compositeAlpha = composite;
        sci.presentMode = presentMode;
        sci.clipped = VK_TRUE;
        if (vkCreateSwapchainKHR(device, &sci, nullptr, &swapchain) != VK_SUCCESS) {
            LOGE("vkCreateSwapchainKHR failed");
            swapchain = VK_NULL_HANDLE;
            return false;
        }

        uint32_t actualCount = 0;
        vkGetSwapchainImagesKHR(device, swapchain, &actualCount, nullptr);
        swapchainImages.resize(actualCount);
        vkGetSwapchainImagesKHR(device, swapchain, &actualCount, swapchainImages.data());

        swapchainImageViews.assign(actualCount, VK_NULL_HANDLE);
        for (uint32_t i = 0; i < actualCount; ++i) {
            VkImageViewCreateInfo ivci{};
            ivci.sType = VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO;
            ivci.image = swapchainImages[i];
            ivci.viewType = VK_IMAGE_VIEW_TYPE_2D;
            ivci.format = swapchainFormat;
            ivci.components.r = VK_COMPONENT_SWIZZLE_IDENTITY;
            ivci.components.g = VK_COMPONENT_SWIZZLE_IDENTITY;
            ivci.components.b = VK_COMPONENT_SWIZZLE_IDENTITY;
            ivci.components.a = VK_COMPONENT_SWIZZLE_IDENTITY;
            ivci.subresourceRange.aspectMask = VK_IMAGE_ASPECT_COLOR_BIT;
            ivci.subresourceRange.baseMipLevel = 0;
            ivci.subresourceRange.levelCount = 1;
            ivci.subresourceRange.baseArrayLayer = 0;
            ivci.subresourceRange.layerCount = 1;
            if (vkCreateImageView(device, &ivci, nullptr, &swapchainImageViews[i]) != VK_SUCCESS) {
                LOGE("vkCreateImageView failed for swapchain image %u", i);
                return false;
            }
        }

        // Depth attachment: prefer D24S8, fall back to D32F / D16
        VkFormat depthFormat = VK_FORMAT_UNDEFINED;
        const VkFormat depthCandidates[] = {VK_FORMAT_D24_UNORM_S8_UINT, VK_FORMAT_D32_SFLOAT, VK_FORMAT_D16_UNORM};
        for (VkFormat fmt : depthCandidates) {
            VkFormatProperties fp{};
            vkGetPhysicalDeviceFormatProperties(physicalDevice, fmt, &fp);
            if (fp.optimalTilingFeatures & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) {
                depthFormat = fmt;
                break;
            }
        }
        if (depthFormat == VK_FORMAT_UNDEFINED) {
            LOGE("No depth-stencil attachment format supported");
            return false;
        }
        if (!createDepthResources(depthFormat, extent)) return false;

        if (!createRenderPassAndPipeline(depthFormat)) return false;

        // Sync objects
        VkSemaphoreCreateInfo semInfo{};
        semInfo.sType = VK_STRUCTURE_TYPE_SEMAPHORE_CREATE_INFO;
        if (vkCreateSemaphore(device, &semInfo, nullptr, &imageAvailable) != VK_SUCCESS) {
            LOGE("vkCreateSemaphore failed");
            return false;
        }
        renderFinished.assign(actualCount, VK_NULL_HANDLE);
        for (uint32_t i = 0; i < actualCount; ++i) {
            if (vkCreateSemaphore(device, &semInfo, nullptr, &renderFinished[i]) != VK_SUCCESS) {
                LOGE("vkCreateSemaphore failed (renderFinished)");
                return false;
            }
        }
        VkFenceCreateInfo fci{};
        fci.sType = VK_STRUCTURE_TYPE_FENCE_CREATE_INFO;
        fci.flags = VK_FENCE_CREATE_SIGNALED_BIT;
        if (vkCreateFence(device, &fci, nullptr, &inFlightFence) != VK_SUCCESS) {
            LOGE("vkCreateFence failed");
            return false;
        }

        metricWidth.store((float)extent.width);
        metricHeight.store((float)extent.height);
        LOGI("Swapchain ready: %ux%u, format %d, images %u", extent.width, extent.height, (int)swapchainFormat, actualCount);
        return true;
    }

    bool createDepthResources(VkFormat depthFormat, VkExtent2D extent) {
        VkImageCreateInfo ici{};
        ici.sType = VK_STRUCTURE_TYPE_IMAGE_CREATE_INFO;
        ici.imageType = VK_IMAGE_TYPE_2D;
        ici.format = depthFormat;
        ici.extent = {extent.width, extent.height, 1};
        ici.mipLevels = 1;
        ici.arrayLayers = 1;
        ici.samples = VK_SAMPLE_COUNT_1_BIT;
        ici.tiling = VK_IMAGE_TILING_OPTIMAL;
        ici.usage = VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT;
        ici.sharingMode = VK_SHARING_MODE_EXCLUSIVE;
        ici.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        if (vkCreateImage(device, &ici, nullptr, &depthImage) != VK_SUCCESS) {
            LOGE("vkCreateImage failed for depth");
            return false;
        }
        VkMemoryRequirements req{};
        vkGetImageMemoryRequirements(device, depthImage, &req);
        uint32_t type = findMemoryType(req.memoryTypeBits, VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT);
        if (type == UINT32_MAX) {
            LOGE("No device local memory for depth image");
            return false;
        }
        VkMemoryAllocateInfo mai{};
        mai.sType = VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO;
        mai.allocationSize = req.size;
        mai.memoryTypeIndex = type;
        if (vkAllocateMemory(device, &mai, nullptr, &depthMemory) != VK_SUCCESS) {
            LOGE("vkAllocateMemory failed for depth");
            return false;
        }
        if (vkBindImageMemory(device, depthImage, depthMemory, 0) != VK_SUCCESS) {
            LOGE("vkBindImageMemory failed for depth");
            return false;
        }
        VkImageViewCreateInfo ivci{};
        ivci.sType = VK_STRUCTURE_TYPE_IMAGE_VIEW_CREATE_INFO;
        ivci.image = depthImage;
        ivci.viewType = VK_IMAGE_VIEW_TYPE_2D;
        ivci.format = depthFormat;
        ivci.subresourceRange.aspectMask = VK_IMAGE_ASPECT_DEPTH_BIT;
        ivci.subresourceRange.baseMipLevel = 0;
        ivci.subresourceRange.levelCount = 1;
        ivci.subresourceRange.baseArrayLayer = 0;
        ivci.subresourceRange.layerCount = 1;
        if (vkCreateImageView(device, &ivci, nullptr, &depthImageView) != VK_SUCCESS) {
            LOGE("vkCreateImageView failed for depth");
            return false;
        }
        return true;
    }

    bool createRenderPassAndPipeline(VkFormat depthFormat) {
        VkAttachmentDescription colorAtt{};
        colorAtt.format = swapchainFormat;
        colorAtt.samples = VK_SAMPLE_COUNT_1_BIT;
        colorAtt.loadOp = VK_ATTACHMENT_LOAD_OP_CLEAR;
        colorAtt.storeOp = VK_ATTACHMENT_STORE_OP_STORE;
        colorAtt.stencilLoadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
        colorAtt.stencilStoreOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
        colorAtt.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        colorAtt.finalLayout = VK_IMAGE_LAYOUT_PRESENT_SRC_KHR;

        VkAttachmentDescription depthAtt{};
        depthAtt.format = depthFormat;
        depthAtt.samples = VK_SAMPLE_COUNT_1_BIT;
        depthAtt.loadOp = VK_ATTACHMENT_LOAD_OP_CLEAR;
        depthAtt.storeOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
        depthAtt.stencilLoadOp = VK_ATTACHMENT_LOAD_OP_DONT_CARE;
        depthAtt.stencilStoreOp = VK_ATTACHMENT_STORE_OP_DONT_CARE;
        depthAtt.initialLayout = VK_IMAGE_LAYOUT_UNDEFINED;
        depthAtt.finalLayout = VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL;

        VkAttachmentDescription attachments[2] = {colorAtt, depthAtt};

        VkAttachmentReference colorRef{};
        colorRef.attachment = 0;
        colorRef.layout = VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL;
        VkAttachmentReference depthRef{};
        depthRef.attachment = 1;
        depthRef.layout = VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL;

        VkSubpassDescription subpass{};
        subpass.pipelineBindPoint = VK_PIPELINE_BIND_POINT_GRAPHICS;
        subpass.colorAttachmentCount = 1;
        subpass.pColorAttachments = &colorRef;
        subpass.pDepthStencilAttachment = &depthRef;

        VkSubpassDependency dep{};
        dep.srcSubpass = VK_SUBPASS_EXTERNAL;
        dep.dstSubpass = 0;
        dep.srcStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT;
        dep.dstStageMask = VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT;
        dep.srcAccessMask = 0;
        dep.dstAccessMask = VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT;

        VkRenderPassCreateInfo rpci{};
        rpci.sType = VK_STRUCTURE_TYPE_RENDER_PASS_CREATE_INFO;
        rpci.attachmentCount = 2;
        rpci.pAttachments = attachments;
        rpci.subpassCount = 1;
        rpci.pSubpasses = &subpass;
        rpci.dependencyCount = 1;
        rpci.pDependencies = &dep;
        if (vkCreateRenderPass(device, &rpci, nullptr, &renderPass) != VK_SUCCESS) {
            LOGE("vkCreateRenderPass failed");
            return false;
        }

        // Framebuffers
        framebuffers.assign(swapchainImageViews.size(), VK_NULL_HANDLE);
        for (size_t i = 0; i < swapchainImageViews.size(); ++i) {
            VkImageView views[2] = {swapchainImageViews[i], depthImageView};
            VkFramebufferCreateInfo fbci{};
            fbci.sType = VK_STRUCTURE_TYPE_FRAMEBUFFER_CREATE_INFO;
            fbci.renderPass = renderPass;
            fbci.attachmentCount = 2;
            fbci.pAttachments = views;
            fbci.width = swapchainExtent.width;
            fbci.height = swapchainExtent.height;
            fbci.layers = 1;
            if (vkCreateFramebuffer(device, &fbci, nullptr, &framebuffers[i]) != VK_SUCCESS) {
                LOGE("vkCreateFramebuffer failed");
                return false;
            }
        }

        // Shader modules from embedded SPIR-V
        VkShaderModule vertModule = createShaderModule(SCENE_VERT_SPV, SCENE_VERT_SPV_SIZE);
        VkShaderModule fragModule = createShaderModule(SCENE_FRAG_SPV, SCENE_FRAG_SPV_SIZE);
        if (vertModule == VK_NULL_HANDLE || fragModule == VK_NULL_HANDLE) {
            LOGE("Shader module creation failed");
            if (vertModule) vkDestroyShaderModule(device, vertModule, nullptr);
            if (fragModule) vkDestroyShaderModule(device, fragModule, nullptr);
            return false;
        }

        VkPipelineShaderStageCreateInfo stages[2]{};
        stages[0].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        stages[0].stage = VK_SHADER_STAGE_VERTEX_BIT;
        stages[0].module = vertModule;
        stages[0].pName = "main";
        stages[1].sType = VK_STRUCTURE_TYPE_PIPELINE_SHADER_STAGE_CREATE_INFO;
        stages[1].stage = VK_SHADER_STAGE_FRAGMENT_BIT;
        stages[1].module = fragModule;
        stages[1].pName = "main";

        VkVertexInputBindingDescription bindDesc{};
        bindDesc.binding = 0;
        bindDesc.stride = sizeof(Vertex);
        bindDesc.inputRate = VK_VERTEX_INPUT_RATE_VERTEX;

        VkVertexInputAttributeDescription attrDescs[3]{};
        attrDescs[0].location = 0;
        attrDescs[0].binding = 0;
        attrDescs[0].format = VK_FORMAT_R32G32B32_SFLOAT;
        attrDescs[0].offset = 0;
        attrDescs[1].location = 1;
        attrDescs[1].binding = 0;
        attrDescs[1].format = VK_FORMAT_R32G32B32_SFLOAT;
        attrDescs[1].offset = 12;
        attrDescs[2].location = 2;
        attrDescs[2].binding = 0;
        attrDescs[2].format = VK_FORMAT_R32G32B32A32_SFLOAT;
        attrDescs[2].offset = 24;

        VkPipelineVertexInputStateCreateInfo vi{};
        vi.sType = VK_STRUCTURE_TYPE_PIPELINE_VERTEX_INPUT_STATE_CREATE_INFO;
        vi.vertexBindingDescriptionCount = 1;
        vi.pVertexBindingDescriptions = &bindDesc;
        vi.vertexAttributeDescriptionCount = 3;
        vi.pVertexAttributeDescriptions = attrDescs;

        VkPipelineInputAssemblyStateCreateInfo ia{};
        ia.sType = VK_STRUCTURE_TYPE_PIPELINE_INPUT_ASSEMBLY_STATE_CREATE_INFO;
        ia.topology = VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
        ia.primitiveRestartEnable = VK_FALSE;

        VkPipelineViewportStateCreateInfo vpState{};
        vpState.sType = VK_STRUCTURE_TYPE_PIPELINE_VIEWPORT_STATE_CREATE_INFO;
        vpState.viewportCount = 1;
        vpState.scissorCount = 1;

        VkPipelineRasterizationStateCreateInfo rs{};
        rs.sType = VK_STRUCTURE_TYPE_PIPELINE_RASTERIZATION_STATE_CREATE_INFO;
        rs.depthClampEnable = VK_FALSE;
        rs.rasterizerDiscardEnable = VK_FALSE;
        rs.polygonMode = VK_POLYGON_MODE_FILL;
        rs.cullMode = VK_CULL_MODE_NONE;
        rs.frontFace = VK_FRONT_FACE_COUNTER_CLOCKWISE;
        rs.depthBiasEnable = VK_FALSE;
        rs.lineWidth = 1.0f;

        VkPipelineMultisampleStateCreateInfo ms{};
        ms.sType = VK_STRUCTURE_TYPE_PIPELINE_MULTISAMPLE_STATE_CREATE_INFO;
        ms.rasterizationSamples = VK_SAMPLE_COUNT_1_BIT;
        ms.sampleShadingEnable = VK_FALSE;

        VkPipelineDepthStencilStateCreateInfo ds{};
        ds.sType = VK_STRUCTURE_TYPE_PIPELINE_DEPTH_STENCIL_STATE_CREATE_INFO;
        ds.depthTestEnable = VK_TRUE;
        ds.depthWriteEnable = VK_TRUE;
        ds.depthCompareOp = VK_COMPARE_OP_LESS_OR_EQUAL;
        ds.depthBoundsTestEnable = VK_FALSE;
        ds.stencilTestEnable = VK_FALSE;

        VkPipelineColorBlendAttachmentState cbAtt{};
        cbAtt.blendEnable = VK_FALSE;
        cbAtt.colorWriteMask = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT |
                               VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
        VkPipelineColorBlendStateCreateInfo cb{};
        cb.sType = VK_STRUCTURE_TYPE_PIPELINE_COLOR_BLEND_STATE_CREATE_INFO;
        cb.logicOpEnable = VK_FALSE;
        cb.attachmentCount = 1;
        cb.pAttachments = &cbAtt;

        VkDynamicState dynStates[2] = {VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR};
        VkPipelineDynamicStateCreateInfo dyn{};
        dyn.sType = VK_STRUCTURE_TYPE_PIPELINE_DYNAMIC_STATE_CREATE_INFO;
        dyn.dynamicStateCount = 2;
        dyn.pDynamicStates = dynStates;

        VkGraphicsPipelineCreateInfo gpci{};
        gpci.sType = VK_STRUCTURE_TYPE_GRAPHICS_PIPELINE_CREATE_INFO;
        gpci.stageCount = 2;
        gpci.pStages = stages;
        gpci.pVertexInputState = &vi;
        gpci.pInputAssemblyState = &ia;
        gpci.pViewportState = &vpState;
        gpci.pRasterizationState = &rs;
        gpci.pMultisampleState = &ms;
        gpci.pDepthStencilState = &ds;
        gpci.pColorBlendState = &cb;
        gpci.pDynamicState = &dyn;
        gpci.layout = pipelineLayout;
        gpci.renderPass = renderPass;
        gpci.subpass = 0;
        VkResult pr = vkCreateGraphicsPipelines(device, VK_NULL_HANDLE, 1, &gpci, nullptr, &pipeline);
        vkDestroyShaderModule(device, vertModule, nullptr);
        vkDestroyShaderModule(device, fragModule, nullptr);
        if (pr != VK_SUCCESS) {
            LOGE("vkCreateGraphicsPipelines failed (%d)", (int)pr);
            return false;
        }
        return true;
    }

    VkShaderModule createShaderModule(const uint32_t* code, uint32_t sizeBytes) {
        VkShaderModuleCreateInfo ci{};
        ci.sType = VK_STRUCTURE_TYPE_SHADER_MODULE_CREATE_INFO;
        ci.codeSize = (size_t)sizeBytes;
        ci.pCode = code;
        VkShaderModule mod = VK_NULL_HANDLE;
        if (vkCreateShaderModule(device, &ci, nullptr, &mod) != VK_SUCCESS) {
            return VK_NULL_HANDLE;
        }
        return mod;
    }

    void destroySwapchainResources() {
        frameInFlight = false;
        for (VkFramebuffer fb : framebuffers) {
            if (fb != VK_NULL_HANDLE) vkDestroyFramebuffer(device, fb, nullptr);
        }
        framebuffers.clear();
        for (VkSemaphore s : renderFinished) {
            if (s != VK_NULL_HANDLE) vkDestroySemaphore(device, s, nullptr);
        }
        renderFinished.clear();
        if (imageAvailable != VK_NULL_HANDLE) {
            vkDestroySemaphore(device, imageAvailable, nullptr);
            imageAvailable = VK_NULL_HANDLE;
        }
        if (inFlightFence != VK_NULL_HANDLE) {
            vkDestroyFence(device, inFlightFence, nullptr);
            inFlightFence = VK_NULL_HANDLE;
        }
        if (pipeline != VK_NULL_HANDLE) {
            vkDestroyPipeline(device, pipeline, nullptr);
            pipeline = VK_NULL_HANDLE;
        }
        if (renderPass != VK_NULL_HANDLE) {
            vkDestroyRenderPass(device, renderPass, nullptr);
            renderPass = VK_NULL_HANDLE;
        }
        if (depthImageView != VK_NULL_HANDLE) {
            vkDestroyImageView(device, depthImageView, nullptr);
            depthImageView = VK_NULL_HANDLE;
        }
        if (depthImage != VK_NULL_HANDLE) {
            vkDestroyImage(device, depthImage, nullptr);
            depthImage = VK_NULL_HANDLE;
        }
        if (depthMemory != VK_NULL_HANDLE) {
            vkFreeMemory(device, depthMemory, nullptr);
            depthMemory = VK_NULL_HANDLE;
        }
        for (VkImageView v : swapchainImageViews) {
            if (v != VK_NULL_HANDLE) vkDestroyImageView(device, v, nullptr);
        }
        swapchainImageViews.clear();
        if (swapchain != VK_NULL_HANDLE) {
            vkDestroySwapchainKHR(device, swapchain, nullptr);
            swapchain = VK_NULL_HANDLE;
        }
        swapchainImages.clear();
    }

    bool recreateSwapchain() {
        if (device == VK_NULL_HANDLE || surface == VK_NULL_HANDLE) return false;
        vkDeviceWaitIdle(device);
        destroySwapchainResources();
        bool ok = createSwapchainResources();
        if (!ok) LOGW("Swapchain recreation failed; will retry");
        return ok;
    }

    void cleanupAll() {
        if (device != VK_NULL_HANDLE) {
            vkDeviceWaitIdle(device);
        }
        destroySwapchainResources();
        for (Mesh& m : meshes) {
            destroyBuffer(m.buffer, m.memory);
            m.count = 0;
        }
        if (uboMapped && uboMemory != VK_NULL_HANDLE) {
            vkUnmapMemory(device, uboMemory);
            uboMapped = nullptr;
        }
        destroyBuffer(uboBuffer, uboMemory);
        if (pipelineLayout != VK_NULL_HANDLE) {
            vkDestroyPipelineLayout(device, pipelineLayout, nullptr);
            pipelineLayout = VK_NULL_HANDLE;
        }
        if (descriptorPool != VK_NULL_HANDLE) {
            vkDestroyDescriptorPool(device, descriptorPool, nullptr);
            descriptorPool = VK_NULL_HANDLE;
            descriptorSet = VK_NULL_HANDLE;
        }
        if (descriptorSetLayout != VK_NULL_HANDLE) {
            vkDestroyDescriptorSetLayout(device, descriptorSetLayout, nullptr);
            descriptorSetLayout = VK_NULL_HANDLE;
        }
        if (commandPool != VK_NULL_HANDLE) {
            vkDestroyCommandPool(device, commandPool, nullptr);
            commandPool = VK_NULL_HANDLE;
            commandBuffer = VK_NULL_HANDLE;
        }
        if (device != VK_NULL_HANDLE) {
            vkDestroyDevice(device, nullptr);
            device = VK_NULL_HANDLE;
            queue = VK_NULL_HANDLE;
        }
        if (surface != VK_NULL_HANDLE) {
            vkDestroySurfaceKHR(instance, surface, nullptr);
            surface = VK_NULL_HANDLE;
        }
        if (instance != VK_NULL_HANDLE) {
            vkDestroyInstance(instance, nullptr);
            instance = VK_NULL_HANDLE;
        }
        physicalDevice = VK_NULL_HANDLE;
    }
