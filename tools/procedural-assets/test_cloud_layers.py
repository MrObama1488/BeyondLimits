#!/usr/bin/env python3
"""Regression tests for layered cyclic cloud-field generation."""
import unittest
from generate_cloud_layers import render, sample


class CloudLayerTests(unittest.TestCase):
    def test_render_is_deterministic(self):
        self.assertEqual(render(32, 1488, 0.75), render(32, 1488, 0.75))

    def test_full_cycle_returns_to_initial_field(self):
        first = render(32, 1488, 0.0)
        closed = render(32, 1488, 2.0 * 3.141592653589793)
        self.assertEqual(first, closed)

    def test_channels_encode_distinct_layer_fields(self):
        pixel = sample(0.37, 0.62, 64, 1488, 1.2)
        self.assertEqual(len(pixel), 4)
        self.assertGreater(len(set(pixel)), 1)

    def test_phase_changes_the_layered_field(self):
        self.assertNotEqual(render(32, 1488, 0.0),
                            render(32, 1488, 1.0))


if __name__ == "__main__":
    unittest.main()
