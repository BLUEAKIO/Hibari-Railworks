import unittest

from PIL import Image
from verify_guangzhou_glass_waist import S, joins, render


class GlassWaistTest(unittest.TestCase):
    def setUp(self):
        self.single = Image.new('RGBA', (640 * S, 129 * S), 'red')
        self.triple = Image.new('RGBA', (1920 * S, 129 * S), 'yellow')
        self.triple.putpixel((960 * S, 0), (1, 2, 3, 255))

    def test_neighbors(self):
        states = ['LEFT', 'RIGHT', 'MIDDLE', 'SINGLE']
        self.assertEqual({(left, right) for left in states for right in states if joins(left, right)},
                         {('LEFT', 'RIGHT'), ('LEFT', 'MIDDLE'), ('MIDDLE', 'RIGHT'), ('MIDDLE', 'MIDDLE')})

    def test_single_copy(self):
        result = render(1, self.single, self.triple)
        self.assertIsNot(result, self.single)
        self.assertEqual(result.tobytes(), self.single.tobytes())

    def test_pair(self):
        result = render(2, self.single, self.triple)
        self.assertEqual(result.getpixel((40 * S - 1, 0))[3], 0)
        for column in (40, 639, 640, 1239):
            self.assertEqual(result.getpixel((column * S, 0)), (255, 0, 0, 255))
        self.assertEqual(result.getpixel((1240 * S, 0))[3], 0)

    def test_center(self):
        for count in (3, 4, 5):
            result = render(count, self.single, self.triple)
            self.assertEqual(result.size, (count * 640 * S, 129 * S))
            self.assertEqual(result.getpixel((result.width // 2, 0)), (1, 2, 3, 255))
            self.assertEqual(result.getpixel((80 * S, 0)), (255, 255, 0, 255))
