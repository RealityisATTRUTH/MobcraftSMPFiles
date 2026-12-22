#!/usr/bin/env python3
"""Turns the 26.3 source into the 26.4 one: python3 port.py <26.3 project> <where to write it> <26.4 or 26.4.1>

Rules rename what moved, patches/ holds small edits that need thought, and overlay/ adds whole files.
Every rule and patch has to match something, so a change in the 26.3 source that breaks one shows up here."""
import json, pathlib, re, shutil, subprocess, sys
HERE = pathlib.Path(__file__).parent
VERSIONS = {'26.4.1': dict(fabric='0.170.0+26.4.1', needs='26.4.1'), '26.4': dict(fabric='0.169.4+26.4', needs='26.4')}
J = 'src/main/java/com/reality/mobcraft/'
RULES = [
    # what, with
    (r'\bMth\.clamp\(', 'Clamp.clamp(', 'com.reality.mobcraft.compat.Clamp'),
    (r'\bRenderPipelines\.GUI_TEXTURED\b', 'GuiPipeline.TEXTURED', 'net.minecraft.client.gui.GuiPipeline'),
    (r'\bSharedSuggestionProvider\.', 'SuggestionContext.', 'net.minecraft.commands.suggestions.SuggestionContext'),
    (r'\bLevelRenderContext\b', 'LevelSubmitContext', 'net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext'),
    (r'net\.minecraft\.world\.level\.block\.SoundType\.', 'net.minecraft.world.level.block.sounds.BlockSoundSets.', None),
    (r'(?<![\w.])SoundType\.', 'BlockSoundSets.', 'net.minecraft.world.level.block.sounds.BlockSoundSets'),
    (r'\bEntityRendererRegistry\.register\(', 'EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ', ('net.minecraft.client.renderer.entity.EntityRenderers', 'net.minecraft.client.core.registries.BuiltInClientRegistries')),
    (r'extractRenderState\((\w+), (?:mouseX, mouseY|\w+, \w+), (?:delta|a|partialTick)\);', r'extractRenderState(\1);', None),
    (r'ScreenEvents\.afterExtract\(screen\)\.register\(\(s, graphics, mouseX, mouseY, tickProgress\) ->', 'ScreenEvents.afterExtract(screen).register((s, graphics) ->', None),
    (r'(\.getStructureWithPieceAt\([^;]*?\))\.isValid\(\)', r'\1 != null', None),
    (r'\bParticleTypes\.BUBBLE_COLUMN_UP\b', 'BubbleColumnUpParticleOptions.HALF_POP', 'net.minecraft.core.particles.BubbleColumnUpParticleOptions'),
    (r'\bSoundEvents\.HONEYCOMB_WAX_ON\b', 'SoundEvents.HONEYCOMB_WAX_ON.value()', None),
    (r'\bSCULK_BLOCK_BREAK\b', 'SCULK_BREAK', None),
    (r'(SoundEvents\.WOLF_SOUNDS\.get\(\S+\)\.adultSounds\(\)\.growlSound\(\))\.value\(\)', r'BlockSounds.of(\1)', 'com.reality.mobcraft.compat.BlockSounds'),
    (r'(SimpleSoundInstance\.forUI\(SoundEvents\.UI_BUTTON_CLICK)\.value\(\)', r'\1', None),
    (r'\.requires\((\w+) -> \1\.permissions\(\)\.hasPermission\(([\w.]+)\)\)', r'.requires(Commands.hasPermission(new PermissionCheck.Require(\2)))', ('net.minecraft.commands.Commands', 'net.minecraft.server.permissions.PermissionCheck')),
    (r'\bStringArgumentType\b', 'StringArgument', 'net.minecraft.commands.arguments.StringArgument'),
    (r'\bIntegerArgumentType\b', 'IntegerArgument', 'net.minecraft.commands.arguments.IntegerArgument'),
    (r'\bFloatArgumentType\b', 'FloatArgument', 'net.minecraft.commands.arguments.FloatArgument'),
    (r'\bDoubleArgumentType\b', 'DoubleArgument', 'net.minecraft.commands.arguments.DoubleArgument'),
    (r'@Invoker\("renderMapHand"\)', '@Invoker("submitMapHand")', None),
    (r' *@Accessor\("destroyTicks"\).*\n', '', None),
    (r' *gm\.mobcraft\$setDestroyTicks\(0\.0F\);\n', '', None),
    (r'\(graphics, (?:tick|tickCounter|deltaTracker)\) ->', 'graphics ->', None),
    (r'original\.extractRenderState\(graphics, deltaTracker\)', 'original.extractRenderState(graphics)', None),
    (r'void extract\(GuiGraphicsExtractor graphics, DeltaTracker tickCounter\)', 'void extract(GuiGraphicsExtractor graphics)', None),
    (r'draw\(s, graphics, mouseX, mouseY\)', 'draw(s, graphics, graphics.mouseX(), graphics.mouseY())', None),
    (r'\bbutton\.visible = ([^;]*);', r'button.setVisible(\1);', None),
    (r'\bbutton\.visible\b', 'button.isVisible()', None),
    (r'mc\.mouseHandler\.([xy])pos\(\) / scale', lambda m: f'mc.mouseHandler.getScaled{m[1].upper()}Pos(mc.getWindow())', None),
    (r' *double scale = mc\.getWindow\(\)\.getGuiScale\(\);\n(?= *toWorld)', '', None),
    (r'new Slot\(legs, i, 44 \+ i \* 18, 20\)', 'new Slot(legs, i, 44 + i * 18, 20, Slot.Section.CONTAINER)', None),
    (r' \|\| b\.getFluidState\(\)\.is\(Fluids\.FLOWING_LAVA\)', '', None),
]
GONE = ['com.mojang.brigadier.arguments.DoubleArgument', 'com.mojang.brigadier.arguments.StringArgument', 'com.mojang.brigadier.arguments.IntegerArgument', 'com.mojang.brigadier.arguments.FloatArgument',
        'net.minecraft.client.renderer.RenderPipelines', 'net.minecraft.commands.SharedSuggestionProvider', 'net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext',
        'net.minecraft.world.level.block.SoundType', 'net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry']
PART = {'BREAK': 'breakSound', 'STEP': 'stepSound', 'PLACE': 'placeSound', 'HIT': 'hitSound', 'FALL': 'fallSound'}
GROUPED = set((HERE / 'grouped_sounds.txt').read_text().split())

def imports(text, names):
    for name in ([names] if isinstance(names, str) else names or []):
        line = f'import {name};\n'
        own = re.search(r'^package (.*);', text, re.M)[1] == name.rsplit('.', 1)[0]
        if line not in text and not own: text = re.sub(r'^import ', line + 'import ', text, count=1, flags=re.M)
    return text

def mouse(text):
    """Drawing no longer gets the mouse handed to it. The thing it draws on knows where it is."""
    out = re.compile(r'(void (?:extractRenderState|extractBackground|extractWidgetRenderState)\(GuiGraphicsExtractor graphics), int mouseX, int mouseY, float (\w+)\) \{\n')
    while m := out.search(text):
        depth, end = 1, m.end()
        while depth: depth += {'{': 1, '}': -1}.get(text[end], 0); end += 1
        body = text[m.end():end]
        lines = [f'int mouse{a} = graphics.mouse{a}();' for a in 'XY' if re.search(rf'\bmouse{a}\b', body)]
        if re.search(rf'\b{m[2]}\b', body): lines.append(f'float {m[2]} = graphics.partialTicks();')
        text = text[:m.start()] + m[1] + ') {\n' + ''.join(f'        {l}\n' for l in lines) + body + text[end:]
    return text

def suggestions(text):
    """Lists of suggestions are marked as coming from the server."""
    at = 0
    while (at := text.find('.suggests((ctx, builder) ->', at)) >= 0:
        start = at + len('.suggests('); depth, end = 1, start
        while depth: depth += {'(': 1, ')': -1}.get(text[end], 0); end += 1
        body = text[start:end - 1].replace('(ctx, builder)', '(server, ctx, builder)', 1).replace('ctx.getSource()', '((CommandSourceStack) ctx.getSource())')
        text = text[:start] + 'SuggestionProviders.serverOnly(' + body + ')' + text[end - 1:]
        text = imports(text, ('net.minecraft.commands.suggestions.SuggestionProviders', 'net.minecraft.commands.CommandSourceStack'))
        at = start
    return text

def terrain(node):
    """26.4 writes smoothed-out terrain per axis, and the block it's made of lives in the material rule only."""
    if isinstance(node, list): return [terrain(n) for n in node]
    if not isinstance(node, dict): return node
    node = {k: terrain(v) for k, v in node.items() if k != 'default_block'}
    if node.get('type') == 'minecraft:interpolated':
        side, up = node.pop('cell_size_xz'), node.pop('cell_size_y')
        node = dict(node, type='minecraft:upscale', **{a: {'cell_size': n, 'mode': 'interpolate_linear'} for a, n in (('x', side), ('y', up), ('z', side))})
    return node

def main(src, out, version):
    src, out, v = pathlib.Path(src), pathlib.Path(out), VERSIONS[version]
    if (out / 'src').exists(): shutil.rmtree(out / 'src')
    out.mkdir(parents=True, exist_ok=True)
    shutil.copytree(src / 'src', out / 'src')
    for f in ('build.gradle', 'settings.gradle', 'gradle.properties'): shutil.copy(src / f, out / f)
    p = (out / 'gradle.properties').read_text()
    for key, value in dict(minecraft_version=version, loader_version='0.20.1', fabric_version=v['fabric'], loom_version='1.19.7').items(): p = re.sub(rf'^{key}=.*', f'{key}={value}', p, flags=re.M)
    p = re.sub(r'^(mod_version=.*)', rf'\1+{version}', p, flags=re.M); p = re.sub(r'^(jar_version=.*)', rf'\1-mc{version}', p, flags=re.M)
    (out / 'gradle.properties').write_text(p)
    m = out / 'src/main/resources/fabric.mod.json'
    m.write_text(m.read_text().replace('"minecraft": "~26.3"', f'"minecraft": "{v["needs"]}"').replace('"fabricloader": ">=0.19.3"', '"fabricloader": ">=0.20.1"'))
    used = [0] * len(RULES)
    for f in (out / 'src/main/java').rglob('*.java'):
        t = old = f.read_text()
        for i, (what, new, needs) in enumerate(RULES):
            t, n = re.subn(what, new, t)
            used[i] += n
            if n: t = imports(t, needs)
        t = suggestions(mouse(t))
        def sound(m):
            return f'BlockSounds.of(SoundEvents.{m[1]}.{PART[m[2]]}())' if m[1] in GROUPED else m[0]
        t2 = re.sub(r'(?<![\w.])SoundEvents\.([A-Z0-9_]+)_(BREAK|STEP|PLACE|HIT|FALL)\b', sound, t)
        if t2 != t: t = imports(t2, 'com.reality.mobcraft.compat.BlockSounds')
        for g in GONE: t = t.replace(f'import {g};\n', '')
        for name in ('net.minecraft.util.Mth', 'net.minecraft.client.DeltaTracker'):
            line, short = f'import {name};\n', name.rsplit('.', 1)[1]
            if line in t and not re.search(rf'\b{short}\b', t.replace(line, '')): t = t.replace(line, '')
        if t != old: f.write_text(t)
    for (what, *_), n in zip(RULES, used):
        if not n: sys.exit(f'nothing matched: {what}')
    for f in (HERE / 'overlay').rglob('*'):
        if f.is_file(): d = out / f.relative_to(HERE / 'overlay'); d.parent.mkdir(parents=True, exist_ok=True); shutil.copy(f, d)
    for patch in sorted((HERE / 'patches').glob('*.patch')):
        r = subprocess.run(['patch', '-p1', '--no-backup-if-mismatch', '-i', patch.resolve()], cwd=out, capture_output=True, text=True)
        if r.returncode: sys.exit(f'{patch.name} did not fit:\n{r.stdout}{r.stderr}')
    for f in (out / 'src/main/resources/data').glob('*/worldgen/noise_settings/*.json'): f.write_text(json.dumps(terrain(json.loads(f.read_text())), indent=2) + '\n')
    print(f'{version}: ready in {out}')
main(*sys.argv[1:4])
