#!/usr/bin/env python3
"""Regression tests for the 2.5D layered cloud preview generator."""
import math, tempfile, unittest
from pathlib import Path
from generate_cloud_parallax import LAYERS, layer_pixel, render, write_sequence

class CloudParallaxTests(unittest.TestCase):
    def test_fixed_seed_is_deterministic(self):
        self.assertEqual(render(32,1488,0.7,LAYERS[1]), render(32,1488,0.7,LAYERS[1]))
    def test_each_layer_cycle_closes(self):
        for layer in LAYERS:
            self.assertEqual(render(32,1488,0.0,layer), render(32,1488,2.0*math.pi,layer))
    def test_depth_layers_are_distinct(self):
        images=[render(32,1488,0.9,layer) for layer in LAYERS]
        self.assertEqual(len(set(images)),len(LAYERS))
    def test_rgb_is_grayscale_and_alpha_is_bounded(self):
        for layer in LAYERS:
            for u,v in ((0.5,0.5),(0.15,0.42),(0.82,0.63)):
                r,g,b,a=layer_pixel(u,v,64,1488,1.1,layer)
                self.assertEqual((r,g,b),(r,r,r))
                self.assertTrue(0 <= a <= 255)
    def test_phase_changes_each_layer(self):
        for layer in LAYERS:
            self.assertNotEqual(render(32,1488,0.0,layer),render(32,1488,1.0,layer))
    def test_manifest_depth_order_and_hashes(self):
        with tempfile.TemporaryDirectory() as tmp:
            manifest=write_sequence(Path(tmp),64,4,12,1488)
            self.assertEqual([x["name"] for x in manifest["layers"]],["background","midground","foreground"])
            depths=[x["depth"] for x in manifest["layers"]]
            self.assertEqual(depths,sorted(depths,reverse=True))
            for layer in manifest["layers"]:
                self.assertEqual(len(layer["frames"]),4)
                self.assertEqual(len(layer["sha256"]),4)
                for frame in layer["frames"]:
                    self.assertTrue((Path(tmp)/layer["name"]/frame).is_file())

if __name__ == "__main__":
    unittest.main()
