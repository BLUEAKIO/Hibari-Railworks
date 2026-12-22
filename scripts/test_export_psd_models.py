import base64
import copy
import io
import json
from pathlib import Path
import shutil
import tempfile
import unittest

from PIL import Image, PngImagePlugin

from export_psd_models import DEFAULT_MANIFEST, DEFAULT_MANIFESTS, GLASS_MANIFEST, END_MANIFEST, ROOT, ExportError, generate, generate_all, matches_linked_png, matches_output, png_pixels, read_json, write_outputs


def encoded_png(image, **options):
    stream = io.BytesIO()
    image.save(stream, format='PNG', **options)
    return stream.getvalue()


class PngPixelTest(unittest.TestCase):
    def test_reencoding_and_metadata_do_not_change_pixels(self):
        image = Image.new('RGBA', (3, 2), (17, 34, 51, 127))
        metadata = PngImagePlugin.PngInfo()
        metadata.add_text('Software', 'Blockbench')
        a = encoded_png(image, compress_level=0)
        b = encoded_png(image, compress_level=9, pnginfo=metadata)
        self.assertNotEqual(a, b)
        self.assertEqual(png_pixels(a, 'original'), png_pixels(b, 'reencoded'))

    def test_color_modes_palette_and_transparency_compare_as_rgba(self):
        image = Image.new('RGBA', (3, 2), (128, 128, 128, 255))
        reference = png_pixels(encoded_png(image), 'RGBA')
        for mode in ('RGB', 'L', 'LA', 'P'):
            with self.subTest(mode=mode):
                self.assertEqual(reference, png_pixels(encoded_png(image.convert(mode)), mode))
        image.putpixel((1, 0), (30, 60, 90, 127))
        image.putpixel((2, 1), (30, 60, 90, 0))
        palette = image.quantize(colors=256, method=Image.Quantize.FASTOCTREE)
        self.assertEqual(png_pixels(encoded_png(image), 'RGBA alpha'), png_pixels(encoded_png(palette), 'palette alpha'))

    def test_pixel_alpha_and_dimensions_are_not_ignored(self):
        image = Image.new('RGBA', (3, 2), (20, 40, 60, 128))
        original = png_pixels(encoded_png(image), 'original')
        for pixel in ((21, 40, 60, 128), (20, 40, 60, 129)):
            image.putpixel((0, 0), pixel)
            self.assertNotEqual(original, png_pixels(encoded_png(image), 'changed'))
        self.assertNotEqual(original, png_pixels(encoded_png(Image.new('RGBA', (2, 3), (20, 40, 60, 128))), 'resized'))

    def test_emergency_preview_accepts_only_canvas_transparency_cleanup(self):
        source = Path('emergency_doors.bbmodel')
        texture = {'saved': True, 'internal': True}
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / 'glass.png'
            image = Image.new('RGBA', (2, 1), (255, 255, 255, 0))
            image.putpixel((1, 0), (30, 60, 90, 127))
            image.save(path)
            image.putpixel((0, 0), (0, 0, 0, 0))
            preview = encoded_png(image)
            self.assertTrue(matches_linked_png(preview, path, texture, source))
            self.assertFalse(matches_linked_png(preview, path, texture, Path('door_pair.bbmodel')))
            for index, rgba in [(0, (1, 0, 0, 0)), (0, (0, 0, 0, 1)), (1, (31, 60, 90, 127))]:
                changed = image.copy()
                changed.putpixel((index, 0), rgba)
                self.assertFalse(matches_linked_png(encoded_png(changed), path, texture, source))

    def test_invalid_png_is_reported(self):
        with self.assertRaisesRegex(ExportError, 'Cannot decode PNG'):
            png_pixels(b'not a PNG', 'broken preview')


class UtilityKeyExportTest(unittest.TestCase):
    def test_default_export_includes_a_portable_handheld_model(self):
        assets = ROOT / 'resources/assets/hibarirail'
        key = json.loads(generate_all()[assets / 'models/item/utility_key.json'])
        self.assertTrue({'gui', 'firstperson_righthand', 'firstperson_lefthand',
                         'thirdperson_righthand', 'thirdperson_lefthand'} <= key['display'].keys())
        materials = {face['texture'] for cube in key['elements'] for face in cube['faces'].values()}
        self.assertEqual({'#metal'}, materials)
        self.assertEqual('hibarirail:item/utility_key', key['textures']['metal'])
        with Image.open(assets / 'textures/item/utility_key.png') as metal:
            self.assertEqual((32, 32), metal.size)


class PsdModelExportTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.manifest_path = self.root / DEFAULT_MANIFEST
        self.manifest_path.parent.mkdir(parents=True)
        shutil.copyfile(ROOT / DEFAULT_MANIFEST, self.manifest_path)
        self.source = self.manifest_path.parent / 'door_pair.bbmodel'
        shutil.copyfile(ROOT / 'modeling/guangzhou_2017/door_pair.bbmodel', self.source)
        self.project = read_json(self.source)
        self.manifest = read_json(self.manifest_path)
        for texture in self.project['textures']:
            source_png = (ROOT / 'modeling/guangzhou_2017' / texture['relative_path']).resolve()
            target_png = self.source.parent / texture['relative_path']
            target_png.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source_png, target_png)

    def save(self):
        self.source.write_text(json.dumps(self.project), encoding='utf-8')
        self.manifest_path.write_text(json.dumps(self.manifest), encoding='utf-8')

    def cube(self, group):
        reference = next(g for g in self.project['outliner'] if g['name'] == group)['children'][0]
        return next(c for c in self.project['elements'] if c['uuid'] == reference)

    def exported(self, group):
        spec = next(s for s in self.manifest['exports'] if s['group'] == group)
        return json.loads(generate(self.root)[(self.root / spec['output']).resolve()])

    def test_portable_project_and_deterministic_exports(self):
        # A checkout under a completely different directory resolves all linked textures.
        first = generate(self.root)
        self.assertEqual(first, generate(self.root))
        self.assertEqual(4, len(first))
        write_outputs(first)
        for path, content in first.items():
            self.assertEqual(content, path.read_bytes())

    def test_body_preview_and_uv_restore_leaf_local_space(self):
        for side in ('left', 'right'):
            cube = self.cube('body_' + side)
            model = self.exported('body_' + side)
            offset = 0 if side == 'left' else -16
            self.assertEqual(cube['from'][0] - offset, model['elements'][0]['from'][0])
            self.assertEqual(cube['origin'][0] - offset, model['elements'][0]['rotation']['origin'][0])
            self.assertEqual([n / 2 for n in cube['faces']['north']['uv']],
                             model['elements'][0]['faces']['north']['uv'])
            self.assertEqual({'thirdperson_righthand': {'scale': [0.3, 0.3, 0.3]}}, model['display'])
            self.assertFalse(model['ambientocclusion'])

    def test_windows_checkout_line_endings_are_not_stale(self):
        outputs = generate(self.root)
        for path, content in outputs.items():
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(content.replace(b'\n', b'\r\n'))
            self.assertTrue(matches_output(path, content))
        before = {path: path.read_bytes() for path in outputs}
        write_outputs(outputs)
        self.assertEqual(before, {path: path.read_bytes() for path in outputs})

    def test_position_size_and_uv_edits_reach_standalone_export(self):
        cube = self.cube('waist_right')
        write_outputs(generate(self.root))
        old = self.exported('waist_right')['elements'][0]
        cube['from'][0] += 0.25
        cube['to'][1] += 0.5
        cube['faces']['north']['uv'] = [159, 0, 477, 129]
        cube['faces']['north']['rotation'] = 90
        self.save()
        self.assertTrue(any(not matches_output(path, content) for path, content in generate(self.root).items()))
        new = self.exported('waist_right')['elements'][0]
        self.assertEqual(old['from'][0] + 0.25, new['from'][0])
        self.assertEqual(old['to'][1] + 0.5, new['to'][1])
        self.assertEqual([4, 0, 12, 16], new['faces']['north']['uv'])
        self.assertEqual(90, new['faces']['north']['rotation'])
        self.assertEqual('#waist', new['faces']['north']['texture'])

    def test_waist_preview_can_use_different_pixel_resolutions(self):
        fixed = self.exported('waist_left')['textures']
        for texture_index in (2, 3, 4):
            texture = self.project['textures'][texture_index]
            for side in ('left', 'right'):
                for face in ('north', 'south'):
                    self.cube('waist_' + side)['faces'][face].update(
                        texture=texture_index, uv=[0, 0, texture['uv_width'], texture['uv_height']])
            self.save()
            self.assertEqual([0, 0, 16, 16], self.exported('waist_left')['elements'][0]['faces']['north']['uv'])
            self.assertEqual(fixed, self.exported('waist_left')['textures'])

    def test_fixed_notice_bindings_keep_their_own_uv_resolution(self):
        for side in ('left', 'right'):
            group = next(g for g in self.project['outliner'] if g['name'] == 'waist_' + side)
            model = self.exported('waist_' + side)
            spec = next(s for s in self.manifest['exports'] if s['group'] == 'waist_' + side)
            self.assertEqual(len(group['children']), len(model['elements']))
            for cube_id, exported in zip(group['children'], model['elements']):
                cube = next(c for c in self.project['elements'] if c['uuid'] == cube_id)
                for direction, face in cube['faces'].items():
                    if face.get('texture') is None:
                        continue
                    texture = self.project['textures'][face['texture']]
                    actual = exported['faces'][direction]
                    expected_uv = [round(n * 16 / texture['uv_width' if i % 2 == 0 else 'uv_height'], 8)
                                   for i, n in enumerate(face['uv'])]
                    self.assertEqual(expected_uv, actual['uv'])
                    if actual['texture'] == '#waist':
                        self.assertIn(texture['name'], ('door_gap.png', 'door_equipment_live.png', 'door_rail_live.png'))
                    else:
                        key = actual['texture'][1:]
                        self.assertIn(key, spec['fixed_textures'])
                        self.assertTrue(model['textures'][key].endswith('/' + texture['name']))
            self.assertEqual(1, len(model['textures']))

    def test_switchable_waist_artwork_never_rebinds_fixed_notices(self):
        baseline = {side: self.exported('waist_' + side) for side in ('left', 'right')}
        for side in ('left', 'right'):
            for face in self.cube('waist_' + side)['faces'].values():
                if face.get('texture') is not None:
                    face.update(texture=3, uv=[0, 0, 640, 129])
        self.save()
        for side in ('left', 'right'):
            edited = self.exported('waist_' + side)
            self.assertEqual(baseline[side]['textures'], edited['textures'])
            self.assertEqual(baseline[side]['elements'][1:], edited['elements'][1:])
            self.assertTrue(all(f['texture'] == '#waist' for f in edited['elements'][0]['faces'].values()))

    def test_invalid_fixed_materials_leave_exports_untouched(self):
        baseline = generate(self.root)
        write_outputs(baseline)
        original = copy.deepcopy(self.manifest)
        for binding in (
                {},  # The authored notice cannot silently become waist artwork.
                {'waist': 'hibarirail:psd/guangzhou_2017/waist/door_notice_light_bell'},
                {'notice': 'hibarirail:block/railway/guangzhou-railway-platform-door/guangzhou_psd_door_leaf_left'},
                {'notice': 'hibarirail:psd/guangzhou_2017/waist/missing'},
                {'notice': 42},
                {'not-valid': 'hibarirail:psd/guangzhou_2017/waist/door_notice_light_bell'},
                {'a': 'hibarirail:psd/guangzhou_2017/waist/door_gap'},
                {'a': 'hibarirail:psd/guangzhou_2017/waist/door_notice_light_bell',
                 'b': 'hibarirail:psd/guangzhou_2017/waist/door_notice_light_bell'}):
            with self.subTest(binding=binding):
                self.manifest = copy.deepcopy(original)
                next(s for s in self.manifest['exports'] if s['group'] == 'waist_left')['fixed_textures'] = binding
                self.save()
                with self.assertRaises(ExportError):
                    write_outputs(generate(self.root))
                self.assertTrue(all(path.read_bytes() == content for path, content in baseline.items()))

    def test_cube_rotation_and_inflate(self):
        cube = self.cube('waist_left')
        cube.update(rotation=[0, 22.5, 0], rescale=True, inflate=0.002)
        self.save()
        result = self.exported('waist_left')['elements'][0]
        self.assertEqual(22.5, result['rotation']['angle'])
        self.assertTrue(result['rotation']['rescale'])
        self.assertAlmostEqual(cube['from'][2] - 0.002, result['from'][2])

    def test_texture_reordering_keeps_face_binding(self):
        baseline = self.exported('body_left')
        count = len(self.project['textures'])
        self.project['textures'].reverse()
        for cube in self.project['elements']:
            for face in cube['faces'].values():
                if type(face.get('texture')) is int:
                    face['texture'] = count - 1 - face['texture']
        self.save()
        self.assertEqual(baseline, self.exported('body_left'))

    def test_embedded_unsaved_artwork_is_not_silently_lost(self):
        texture = self.project['textures'][2]
        png = (self.source.parent / texture['relative_path']).read_bytes()
        texture['source'] = 'data:image/png;base64,' + base64.b64encode(png).decode()
        self.save()
        generate(self.root)
        image = Image.open(io.BytesIO(png)).convert('RGBA')
        rgba = image.getpixel((0, 0))
        image.putpixel((0, 0), ((rgba[0] + 1) % 256, *rgba[1:]))
        texture['source'] = 'data:image/png;base64,' + base64.b64encode(encoded_png(image)).decode()
        self.save()
        with self.assertRaisesRegex(ExportError, 'Save the edited texture'):
            generate(self.root)

    def test_reencoded_embedded_preview_exports_without_rewriting_png(self):
        baseline = generate(self.root)
        for texture in self.project['textures']:
            path = self.source.parent / texture['relative_path']
            original = path.read_bytes()
            image = Image.open(io.BytesIO(original)).convert('RGBA')
            texture['source'] = 'data:image/png;base64,' + base64.b64encode(encoded_png(image, compress_level=0)).decode()
        self.save()
        self.assertEqual(baseline, generate(self.root))

    def test_invalid_edits_fail_before_overwriting_any_export(self):
        baseline = generate(self.root)
        write_outputs(baseline)
        original = copy.deepcopy(self.project)
        edits = (
            lambda: self.project['outliner'][0].update(rotation=[0, 10, 0]),
            lambda: self.cube('waist_left').update(type='mesh'),
            lambda: self.cube('waist_left').update(rotation=[22.5, 22.5, 0]),
            lambda: self.cube('waist_left').update(rotation=[0, 60, 0]),
            lambda: self.cube('waist_left').update({'to': self.cube('waist_left')['from'].copy()}),
            lambda: self.cube('waist_left')['faces']['north'].update(texture=0),
            lambda: self.cube('waist_left')['faces']['north'].update(uv=[0, 0, 9999, 129]),
            lambda: self.cube('waist_left')['faces']['north'].update(rotation=45),
            lambda: self.cube('waist_left')['faces'].pop('west'),
            lambda: self.cube('body_left').update({'from': [float('nan'), 0, 0]}),
            lambda: self.project['outliner'][0]['children'].append(self.project['outliner'][0]['children'][0]),
        )
        for edit in edits:
            with self.subTest(edit=edits.index(edit)):
                self.project = copy.deepcopy(original)
                edit()
                self.save()
                with self.assertRaises(ExportError):
                    write_outputs(generate(self.root))
                for path, content in baseline.items():
                    self.assertEqual(content, path.read_bytes())

    def test_output_cannot_escape_resources_or_enter_baked_models(self):
        for output in ('../escape.json', 'resources/assets/hibarirail/models/waist.json'):
            with self.subTest(output=output):
                self.manifest['exports'][-1]['output'] = output
                self.save()
                with self.assertRaises(ExportError):
                    generate(self.root)

    def test_missing_group_and_orphan_cube_are_errors(self):
        self.project['outliner'][-1]['name'] = 'renamed_group'
        self.save()
        with self.assertRaisesRegex(ExportError, 'top-level groups'):
            generate(self.root)
        self.project['outliner'].pop()
        self.save()
        with self.assertRaisesRegex(ExportError, 'outside the export groups'):
            generate(self.root)


class GlassModelExportTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        for manifest in DEFAULT_MANIFESTS:
            config = read_json(ROOT / manifest)
            folder = (self.root / manifest).parent
            folder.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / manifest, self.root / manifest)
            shutil.copyfile((ROOT / manifest).parent / config['source'], folder / config['source'])
            for texture in read_json(folder / config['source'])['textures']:
                original = ((ROOT / manifest).parent / texture['relative_path']).resolve()
                target = folder / texture['relative_path']
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(original, target)
        self.manifest_path = self.root / GLASS_MANIFEST
        self.manifest = read_json(self.manifest_path)
        self.source = self.manifest_path.parent / self.manifest['source']
        self.project = read_json(self.source)

    def save(self):
        self.source.write_text(json.dumps(self.project), encoding='utf-8')
        self.manifest_path.write_text(json.dumps(self.manifest), encoding='utf-8')

    def artwork(self):
        group = next(g for g in self.project['outliner'] if g['name'] == 'waist_glass')
        return next(c for c in self.project['elements'] if c['uuid'] == group['children'][0])

    def result(self):
        return json.loads(next(iter(generate(self.root, GLASS_MANIFEST).values())))

    def test_one_adaptive_export_without_baked_reference_geometry(self):
        result = self.result()
        self.assertEqual(3, result['reference_panels'])
        self.assertEqual([1, 1], result['end_insets'])
        self.assertEqual([1840, 104], result['texture_size'])
        self.assertEqual('hibarirail:textures/psd/guangzhou_2017/waist/glass_warning.png', result['texture'])
        self.assertAlmostEqual(4.5 / 1840, result['background_u'])
        self.assertEqual(1, len(result['geometry']['elements']))
        self.assertEqual(8, len(generate_all(self.root, (DEFAULT_MANIFEST, GLASS_MANIFEST, END_MANIFEST))))

    def test_end_exports_keep_reference_models_out_of_runtime_geometry(self):
        outputs = generate(self.root, END_MANIFEST)
        self.assertEqual({'glass_end_left.json', 'glass_end_right.json', 'glass_end_straight.json'},
                         {path.name for path in outputs})
        for path, content in outputs.items():
            model = json.loads(content)
            self.assertIn('/psd/', path.as_posix())
            self.assertEqual({'format_version', 'elements'}, set(model))
            self.assertTrue(model['elements'])
            self.assertTrue(all(face['texture'] == '#waist' for cube in model['elements'] for face in cube['faces'].values()))

    def test_end_geometry_edits_reach_only_the_selected_export(self):
        baseline = generate_all(self.root)
        config = read_json(self.root / END_MANIFEST)
        source = (self.root / END_MANIFEST).parent / config['source']
        project = read_json(source)
        group = next(g for g in project['outliner'] if g['name'] == 'waist_end_left')
        cube = next(c for c in project['elements'] if c['uuid'] == group['children'][0])
        cube['from'][0] += 0.1
        source.write_text(json.dumps(project), encoding='utf-8')
        edited = generate_all(self.root)
        self.assertEqual(['glass_end_left.json'], [p.name for p in baseline if baseline[p] != edited[p]])

    def test_end_single_face_authoring_does_not_manufacture_outer_faces(self):
        config = read_json(self.root / END_MANIFEST)
        project = read_json((self.root / END_MANIFEST).parent / config['source'])
        cubes = {cube['uuid']: cube for cube in project['elements']}
        outputs = generate(self.root, END_MANIFEST)
        for spec in config['exports']:
            group = next(g for g in project['outliner'] if g['name'] == spec['group'])
            expected = [set(d for d, face in cubes[cube]['faces'].items() if face.get('texture') is not None)
                        for cube in group['children'] if cubes[cube].get('export', True)]
            exported = json.loads(outputs[(self.root / spec['output']).resolve()])
            self.assertEqual(expected, [set(c['faces']) for c in exported['elements']])

    def test_invalid_end_edit_does_not_overwrite_other_project_outputs(self):
        baseline = generate_all(self.root)
        write_outputs(baseline)
        config = read_json(self.root / END_MANIFEST)
        source = (self.root / END_MANIFEST).parent / config['source']
        project = read_json(source)
        group = next(g for g in project['outliner'] if g['name'] == 'waist_end_right')
        cube = next(c for c in project['elements'] if c['uuid'] == group['children'][0])
        cube['faces']['north']['uv'][0] = -1
        source.write_text(json.dumps(project), encoding='utf-8')
        with self.assertRaises(ExportError):
            write_outputs(generate_all(self.root))
        self.assertTrue(all(p.read_bytes() == content for p, content in baseline.items()))

    def test_move_and_proportional_resize_reach_export(self):
        cube = self.artwork()
        cube['from'] = [3, 16.04 - 42 * 104 / 1840, 10.97]
        cube['to'] = [45, 16.04, 13.03]
        self.save()
        element = self.result()['geometry']['elements'][0]
        self.assertEqual(3, element['from'][0])
        self.assertAlmostEqual(cube['from'][1], element['from'][1])
        self.assertEqual(13.03, element['to'][2])

    def test_reference_body_edits_do_not_overwrite_existing_glass_models(self):
        original = generate(self.root, GLASS_MANIFEST)
        self.project['elements'][0]['from'][0] += 0.25
        self.save()
        self.assertEqual(original, generate(self.root, GLASS_MANIFEST))
        self.assertTrue(all('/psd/' in p.as_posix() for p in original))

    def test_plane_single_face_and_flipped_uv_are_preserved(self):
        original = copy.deepcopy(self.project)
        for faces in (('north',), ('south',), ('north', 'south')):
            for depth in (10.98, 13.02):
                for flip_u, flip_v in ((False, False), (True, False), (False, True), (True, True)):
                    with self.subTest(faces=faces, depth=depth, flip_u=flip_u, flip_v=flip_v):
                        self.project = copy.deepcopy(original)
                        cube = self.artwork()
                        cube['from'][2], cube['to'][2] = 10.98, depth
                        uv = [1840 if flip_u else 0, 104 if flip_v else 0,
                              0 if flip_u else 1840, 0 if flip_v else 104]
                        for direction, face in cube['faces'].items():
                            face['texture'] = 3 if direction in faces else None
                            face['uv'] = uv.copy()
                        self.save()
                        result = self.result()['geometry']['elements'][0]
                        self.assertEqual(set(faces), set(result['faces']))
                        self.assertEqual(depth, result['to'][2])
                        expected = [16 if flip_u else 0, 16 if flip_v else 0,
                                    0 if flip_u else 16, 0 if flip_v else 16]
                        for face in result['faces'].values():
                            self.assertEqual(expected, face['uv'])

    def test_half_turn_uv_rotation_is_equivalent_to_both_flips(self):
        self.artwork()['faces']['north']['rotation'] = 180
        self.save()
        self.assertEqual(180, self.result()['geometry']['elements'][0]['faces']['north']['rotation'])

    def test_invalid_glass_edits_leave_every_project_export_untouched(self):
        baseline = generate_all(self.root)
        write_outputs(baseline)
        original_project, original_manifest = copy.deepcopy(self.project), copy.deepcopy(self.manifest)
        edits = (
            lambda: self.artwork()['to'].__setitem__(0, 45),  # Would squeeze the text.
            lambda: self.artwork().update(rotation=[0, 22.5, 0]),
            lambda: self.artwork()['faces']['north'].update(uv=[1, 0, 1840, 104]),
            lambda: self.artwork()['faces']['south'].update(rotation=90),
            lambda: self.artwork()['faces']['east'].update(texture=3, uv=[0, 0, 1840, 104]),
            lambda: self.manifest['exports'][0]['settings'].update(reference_panels=2),
            lambda: self.manifest['exports'][0]['settings'].update(end_insets=[-1, 2]),
            lambda: self.manifest['exports'][0].update(background_pixel=1840),
            lambda: self.manifest.update(reference_groups=['waist_glass']),
            lambda: self.artwork()['to'].__setitem__(2, 10.97),
        )
        for index, edit in enumerate(edits):
            with self.subTest(index=index):
                self.project, self.manifest = copy.deepcopy(original_project), copy.deepcopy(original_manifest)
                edit()
                self.save()
                with self.assertRaises(ExportError):
                    write_outputs(generate_all(self.root))
                self.assertTrue(all(path.read_bytes() == content for path, content in baseline.items()))


if __name__ == '__main__':
    unittest.main()
