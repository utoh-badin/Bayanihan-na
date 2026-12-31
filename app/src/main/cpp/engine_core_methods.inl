    // -----------------------------------------------------------------------
    // Lifecycle (called from JNI thread)
    // -----------------------------------------------------------------------

    void start(ANativeWindow* win, int w, int h) {
        std::lock_guard<std::mutex> lock(lifecycleMutex);
        stopLocked();
        if (!win) return;
        window = win;
        pendingWidth.store(std::max(1, w));
        pendingHeight.store(std::max(1, h));
        stopRequested.store(false);
        renderThread = std::thread([this]() { renderThreadMain(); });
    }

    void stop() {
        std::lock_guard<std::mutex> lock(lifecycleMutex);
        stopLocked();
    }

    void stopLocked() {
        if (renderThread.joinable()) {
            stopRequested.store(true);
            renderThread.join();
        }
        if (window) {
            ANativeWindow_release(window);
            window = nullptr;
        }
    }

    void resize(int w, int h) {
        if (w <= 0 || h <= 0) return;
        pendingWidth.store(w);
        pendingHeight.store(h);
        swapchainDirty.store(true);
    }

    // -----------------------------------------------------------------------
    // Scene uploads / input (called from JNI thread)
    // -----------------------------------------------------------------------

    void updateWorld(const float* data, size_t count) {
        if (!data || count == 0) return;
        std::lock_guard<std::mutex> lock(stateMutex);
        pendingWorld.assign(data, data + count);
        worldDirty.store(true);
    }

    void updateScene(const float* data, size_t count) {
        if (!data || count == 0) return;
        std::lock_guard<std::mutex> lock(stateMutex);
        pendingFrame.assign(data, data + count);
        frameDirty.store(true);
    }

    // -----------------------------------------------------------------------
    // Vulkan helpers
    // -----------------------------------------------------------------------

    uint32_t findMemoryType(uint32_t typeFilter, VkMemoryPropertyFlags properties) const {
        VkPhysicalDeviceMemoryProperties memProps{};
        vkGetPhysicalDeviceMemoryProperties(physicalDevice, &memProps);
        for (uint32_t i = 0; i < memProps.memoryTypeCount; ++i) {
            if ((typeFilter & (1u << i)) && (memProps.memoryTypes[i].propertyFlags & properties) == properties) {
                return i;
            }
        }
        return UINT32_MAX;
    }

    bool createBuffer(VkDeviceSize size, VkBufferUsageFlags usage, VkMemoryPropertyFlags properties, VkBuffer& buffer, VkDeviceMemory& memory) {
        VkBufferCreateInfo bci{};
        bci.sType = VK_STRUCTURE_TYPE_BUFFER_CREATE_INFO;
        bci.size = size;
        bci.usage = usage;
        bci.sharingMode = VK_SHARING_MODE_EXCLUSIVE;
        if (vkCreateBuffer(device, &bci, nullptr, &buffer) != VK_SUCCESS) {
            LOGE("vkCreateBuffer failed (%llu bytes)", (unsigned long long)size);
            return false;
        }
        VkMemoryRequirements req{};
        vkGetBufferMemoryRequirements(device, buffer, &req);
        uint32_t type = findMemoryType(req.memoryTypeBits, properties);
        if (type == UINT32_MAX) {
            LOGE("No suitable memory type for buffer");
            vkDestroyBuffer(device, buffer, nullptr);
            buffer = VK_NULL_HANDLE;
            return false;
        }
        VkMemoryAllocateInfo mai{};
        mai.sType = VK_STRUCTURE_TYPE_MEMORY_ALLOCATE_INFO;
        mai.allocationSize = req.size;
        mai.memoryTypeIndex = type;
        if (vkAllocateMemory(device, &mai, nullptr, &memory) != VK_SUCCESS) {
            LOGE("vkAllocateMemory failed for buffer");
            vkDestroyBuffer(device, buffer, nullptr);
            buffer = VK_NULL_HANDLE;
            return false;
        }
        if (vkBindBufferMemory(device, buffer, memory, 0) != VK_SUCCESS) {
            LOGE("vkBindBufferMemory failed");
            vkFreeMemory(device, memory, nullptr);
            vkDestroyBuffer(device, buffer, nullptr);
            memory = VK_NULL_HANDLE;
            buffer = VK_NULL_HANDLE;
            return false;
        }
        return true;
    }

    void destroyBuffer(VkBuffer& buffer, VkDeviceMemory& memory) {
        if (buffer != VK_NULL_HANDLE) {
            vkDestroyBuffer(device, buffer, nullptr);
            buffer = VK_NULL_HANDLE;
        }
        if (memory != VK_NULL_HANDLE) {
            vkFreeMemory(device, memory, nullptr);
            memory = VK_NULL_HANDLE;
        }
    }

    bool uploadMesh(Mesh& mesh, const std::vector<Vertex>& verts) {
        mesh.count = (uint32_t)verts.size();
        if (verts.empty()) return true;
        VkDeviceSize size = (VkDeviceSize)verts.size() * sizeof(Vertex);
        if (!createBuffer(size, VK_BUFFER_USAGE_VERTEX_BUFFER_BIT,
                          VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                          mesh.buffer, mesh.memory)) {
            return false;
        }
        void* mapped = nullptr;
        if (vkMapMemory(device, mesh.memory, 0, size, 0, &mapped) != VK_SUCCESS) {
            LOGE("vkMapMemory failed for mesh upload");
            return false;
        }
        std::memcpy(mapped, verts.data(), (size_t)size);
        vkUnmapMemory(device, mesh.memory);
        return true;
    }

    bool initVulkan() {
        // Instance
        auto enumerateVersion = (PFN_vkEnumerateInstanceVersion)vkGetInstanceProcAddr(nullptr, "vkEnumerateInstanceVersion");
        uint32_t loaderVersion = VK_API_VERSION_1_0;
        if (enumerateVersion) enumerateVersion(&loaderVersion);
        VkApplicationInfo appInfo{};
        appInfo.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
        appInfo.pApplicationName = "IslaBayanihan";
        appInfo.applicationVersion = VK_MAKE_VERSION(1, 0, 0);
        appInfo.pEngineName = "IslaVulkan";
        appInfo.engineVersion = VK_MAKE_VERSION(1, 0, 0);
        appInfo.apiVersion = (loaderVersion >= VK_API_VERSION_1_1) ? VK_API_VERSION_1_1 : loaderVersion;

        const char* instExts[] = {
            VK_KHR_SURFACE_EXTENSION_NAME,
            VK_KHR_ANDROID_SURFACE_EXTENSION_NAME,
        };
        VkInstanceCreateInfo ici{};
        ici.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
        ici.pApplicationInfo = &appInfo;
        ici.enabledExtensionCount = 2;
        ici.ppEnabledExtensionNames = instExts;
        if (vkCreateInstance(&ici, nullptr, &instance) != VK_SUCCESS) {
            if (appInfo.apiVersion != VK_API_VERSION_1_0) {
                // Vulkan 1.0-only drivers (older MediaTek/Mali stacks) reject a 1.1 app info.
                LOGW("vkCreateInstance(Vulkan 1.1) failed; retrying with Vulkan 1.0");
                appInfo.apiVersion = VK_API_VERSION_1_0;
                if (vkCreateInstance(&ici, nullptr, &instance) != VK_SUCCESS) {
                    LOGE("vkCreateInstance failed");
                    return false;
                }
            } else {
                LOGE("vkCreateInstance failed");
                return false;
            }
        }
        LOGI("Vulkan instance created (api %u.%u)", VK_VERSION_MAJOR(appInfo.apiVersion), VK_VERSION_MINOR(appInfo.apiVersion));

        // Surface from ANativeWindow
        VkAndroidSurfaceCreateInfoKHR sci{};
        sci.sType = VK_STRUCTURE_TYPE_ANDROID_SURFACE_CREATE_INFO_KHR;
        sci.window = window;
        if (vkCreateAndroidSurfaceKHR(instance, &sci, nullptr, &surface) != VK_SUCCESS) {
            LOGE("vkCreateAndroidSurfaceKHR failed");
            return false;
        }

        // Physical device with graphics + present queue
        uint32_t deviceCount = 0;
        if (vkEnumeratePhysicalDevices(instance, &deviceCount, nullptr) != VK_SUCCESS || deviceCount == 0) {
            LOGE("No Vulkan physical devices available");
            return false;
        }
        std::vector<VkPhysicalDevice> devices(deviceCount);
        vkEnumeratePhysicalDevices(instance, &deviceCount, devices.data());
        for (VkPhysicalDevice pd : devices) {
            uint32_t qfCount = 0;
            vkGetPhysicalDeviceQueueFamilyProperties(pd, &qfCount, nullptr);
            if (qfCount == 0) continue;
            std::vector<VkQueueFamilyProperties> qfs(qfCount);
            vkGetPhysicalDeviceQueueFamilyProperties(pd, &qfCount, qfs.data());
            for (uint32_t i = 0; i < qfCount; ++i) {
                if ((qfs[i].queueFlags & VK_QUEUE_GRAPHICS_BIT) == 0) continue;
                VkBool32 present = VK_FALSE;
                if (vkGetPhysicalDeviceSurfaceSupportKHR(pd, i, surface, &present) != VK_SUCCESS) continue;
                if (present == VK_TRUE) {
                    physicalDevice = pd;
                    queueFamily = i;
                    break;
                }
            }
            if (physicalDevice != VK_NULL_HANDLE) break;
        }
        if (physicalDevice == VK_NULL_HANDLE) {
            LOGE("No Vulkan device with a graphics+present queue");
            return false;
        }
        VkPhysicalDeviceProperties props{};
        vkGetPhysicalDeviceProperties(physicalDevice, &props);
        LOGI("Vulkan device: %s (api %u.%u.%u)", props.deviceName,
             VK_VERSION_MAJOR(props.apiVersion), VK_VERSION_MINOR(props.apiVersion), VK_VERSION_PATCH(props.apiVersion));

        // Logical device (core Vulkan 1.0/1.1 feature set only, mobile-safe)
        float priority = 1.0f;
        VkDeviceQueueCreateInfo qci{};
        qci.sType = VK_STRUCTURE_TYPE_DEVICE_QUEUE_CREATE_INFO;
        qci.queueFamilyIndex = queueFamily;
        qci.queueCount = 1;
        qci.pQueuePriorities = &priority;
        const char* devExts[] = {VK_KHR_SWAPCHAIN_EXTENSION_NAME};
        VkPhysicalDeviceFeatures features{};
        VkDeviceCreateInfo dci{};
        dci.sType = VK_STRUCTURE_TYPE_DEVICE_CREATE_INFO;
        dci.queueCreateInfoCount = 1;
        dci.pQueueCreateInfos = &qci;
        dci.enabledExtensionCount = 1;
        dci.ppEnabledExtensionNames = devExts;
        dci.pEnabledFeatures = &features;
        if (vkCreateDevice(physicalDevice, &dci, nullptr, &device) != VK_SUCCESS) {
            LOGE("vkCreateDevice failed");
            return false;
        }
        vkGetDeviceQueue(device, queueFamily, 0, &queue);

        // Command pool + persistent command buffer.
        // RESET_COMMAND_BUFFER_BIT is required because recordCommands() resets the
        // single command buffer every frame; Mali/Adreno drivers reject the reset
        // (leaving the buffer unresettable and the swapchain black) without it.
        VkCommandPoolCreateInfo cpci{};
        cpci.sType = VK_STRUCTURE_TYPE_COMMAND_POOL_CREATE_INFO;
        cpci.flags = VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT;
        cpci.queueFamilyIndex = queueFamily;
        if (vkCreateCommandPool(device, &cpci, nullptr, &commandPool) != VK_SUCCESS) {
            LOGE("vkCreateCommandPool failed");
            return false;
        }
        VkCommandBufferAllocateInfo cbai{};
        cbai.sType = VK_STRUCTURE_TYPE_COMMAND_BUFFER_ALLOCATE_INFO;
        cbai.commandPool = commandPool;
        cbai.level = VK_COMMAND_BUFFER_LEVEL_PRIMARY;
        cbai.commandBufferCount = 1;
        if (vkAllocateCommandBuffers(device, &cbai, &commandBuffer) != VK_SUCCESS) {
            LOGE("vkAllocateCommandBuffers failed");
            return false;
        }

        if (!createUniformResources()) return false;
        if (!createPrimitiveMeshes()) return false;
        rebuildTerrain();
        // The swapchain is created by the render loop's retry path (recreateSwapchain)
        // so transient failures (e.g. zero-sized surface right after creation) are
        // retried instead of permanently disabling the renderer.
        swapchainDirty.store(true);
        return true;
    }

    bool createUniformResources() {
        if (!createBuffer(sizeof(SceneUbo), VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT,
                          VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                          uboBuffer, uboMemory)) {
            return false;
        }
        if (vkMapMemory(device, uboMemory, 0, sizeof(SceneUbo), 0, &uboMapped) != VK_SUCCESS) {
            LOGE("vkMapMemory failed for UBO");
            return false;
        }

        VkDescriptorSetLayoutBinding binding{};
        binding.binding = 0;
        binding.descriptorType = VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
        binding.descriptorCount = 1;
        binding.stageFlags = VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT;
        VkDescriptorSetLayoutCreateInfo dslci{};
        dslci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_LAYOUT_CREATE_INFO;
        dslci.bindingCount = 1;
        dslci.pBindings = &binding;
        if (vkCreateDescriptorSetLayout(device, &dslci, nullptr, &descriptorSetLayout) != VK_SUCCESS) {
            LOGE("vkCreateDescriptorSetLayout failed");
            return false;
        }

        VkDescriptorPoolSize poolSize{};
        poolSize.type = VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
        poolSize.descriptorCount = 1;
        VkDescriptorPoolCreateInfo dpci{};
        dpci.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_POOL_CREATE_INFO;
        dpci.maxSets = 1;
        dpci.poolSizeCount = 1;
        dpci.pPoolSizes = &poolSize;
        if (vkCreateDescriptorPool(device, &dpci, nullptr, &descriptorPool) != VK_SUCCESS) {
            LOGE("vkCreateDescriptorPool failed");
            return false;
        }

        VkDescriptorSetAllocateInfo dsai{};
        dsai.sType = VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO;
        dsai.descriptorPool = descriptorPool;
        dsai.descriptorSetCount = 1;
        dsai.pSetLayouts = &descriptorSetLayout;
        if (vkAllocateDescriptorSets(device, &dsai, &descriptorSet) != VK_SUCCESS) {
            LOGE("vkAllocateDescriptorSets failed");
            return false;
        }

        VkDescriptorBufferInfo dbi{};
        dbi.buffer = uboBuffer;
        dbi.offset = 0;
        dbi.range = sizeof(SceneUbo);
        VkWriteDescriptorSet write{};
        write.sType = VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET;
        write.dstSet = descriptorSet;
        write.dstBinding = 0;
        write.descriptorCount = 1;
        write.descriptorType = VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
        write.pBufferInfo = &dbi;
        vkUpdateDescriptorSets(device, 1, &write, 0, nullptr);

        VkPushConstantRange pcr{};
        pcr.stageFlags = VK_SHADER_STAGE_VERTEX_BIT;
        pcr.offset = 0;
        pcr.size = sizeof(PushConstants);
        VkPipelineLayoutCreateInfo plci{};
        plci.sType = VK_STRUCTURE_TYPE_PIPELINE_LAYOUT_CREATE_INFO;
        plci.setLayoutCount = 1;
        plci.pSetLayouts = &descriptorSetLayout;
        plci.pushConstantRangeCount = 1;
        plci.pPushConstantRanges = &pcr;
        if (vkCreatePipelineLayout(device, &plci, nullptr, &pipelineLayout) != VK_SUCCESS) {
            LOGE("vkCreatePipelineLayout failed");
            return false;
        }
        return true;
    }

    bool createPrimitiveMeshes() {
        bool ok = true;
        ok = ok && uploadMesh(meshes[kMeshCube], buildCube());
        ok = ok && uploadMesh(meshes[kMeshPyramid], buildPyramid());
        ok = ok && uploadMesh(meshes[kMeshCylinder], buildCylinder());
        ok = ok && uploadMesh(meshes[kMeshSphere], buildSphere());
        ok = ok && uploadMesh(meshes[kMeshPlane], buildPlane());
        if (!ok) LOGE("Failed to upload primitive meshes");
        return ok;
    }

    void rebuildTerrain() {
        if (device == VK_NULL_HANDLE) return;
        destroyBuffer(meshes[kMeshTerrain].buffer, meshes[kMeshTerrain].memory);
        meshes[kMeshTerrain].count = 0;
        std::vector<Vertex> verts = buildTerrain(world);
        if (!uploadMesh(meshes[kMeshTerrain], verts)) {
            LOGE("Failed to upload terrain mesh");
        }
    }

