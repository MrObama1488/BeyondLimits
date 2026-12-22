#!/usr/bin/env python3
"""Tests for stylized cloud silhouette masks."""
import unittest
from generate_cloud_silhouette import render, silhouette_fields


class CloudSilhouetteTests(unittest.TestCase):
    def test_render_is_deterministic(self):
        self.assertEqual(render(64, 1488, 0.4), render(64, 1488, 0.4))

    def test_cycle_closes_exactly(self):
        self.assertEqual(render(64, 1488, 0.0),
                         render(64, 1488, 2.0 * math.pi))

    def test_cap_is_wider_than_neck(self):
        cap = silhouette_fields(0.20, 0.405, 1488, 0.0)[3]
        neck = silhouette_fields(0.20, 0.705, 1488, 0.0)[3]
        self.assertGreater(cap, neck)

    def test_background_is_transparent(self):
        self.assertEqual(silhouette_fields(0.02, 0.02, 1488, 0.0)[3], 0.0)

    def test_motion_changes_edge_field(self):
        self.assertNotEqual(render(64, 1488, 0.0),
                            render(64, 1488, 1.0))


if __name__ == "__main__":
    import math
    unittest.main()
