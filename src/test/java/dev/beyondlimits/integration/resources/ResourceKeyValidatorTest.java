package dev.beyondlimits.integration.resources;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ResourceKeyValidatorTest {
    @Test
    void acceptsNamespacedMinecraftResourceKeys() {
        assertTrue(ResourceKeyValidator.isValid("beyondlimits:vfx/masks/core_bloom"));
        assertTrue(ResourceKeyValidator.isValid("minecraft:block/stone"));
    }

    @Test
    void rejectsTraversalAndMalformedIdentifiers() {
        assertFalse(ResourceKeyValidator.isValid("beyondlimits:../outside"));
        assertFalse(ResourceKeyValidator.isValid("beyondlimits:/absolute"));
        assertFalse(ResourceKeyValidator.isValid("beyondlimits:folder//asset"));
        assertFalse(ResourceKeyValidator.isValid("BeyondLimits:asset"));
        assertFalse(ResourceKeyValidator.isValid("beyondlimits:asset:extra"));
        assertFalse(ResourceKeyValidator.isValid("beyondlimits:folder\\asset"));
        assertFalse(ResourceKeyValidator.isValid("asset_without_namespace"));
    }

    @Test
    void requireValidReturnsOriginalIdentifierOrThrows() {
        assertEquals("beyondlimits:vfx/mask",
                ResourceKeyValidator.requireValid("beyondlimits:vfx/mask"));
        assertThrows(IllegalArgumentException.class,
                () -> ResourceKeyValidator.requireValid("bad id"));
    }
}
