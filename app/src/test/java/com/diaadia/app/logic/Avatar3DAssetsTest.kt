package com.diaadia.app.logic

import com.diaadia.app.ui.AvatarViewerAssetPolicy
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class Avatar3DAssetsTest {

    private fun gardenAssetsDir(): File =
        listOf(File("src/main/assets/garden3d"), File("app/src/main/assets/garden3d"))
            .firstOrNull { it.isDirectory }
            ?: error("Could not locate assets/garden3d from ${File(".").absolutePath}")

    private fun runNode(
        args: List<String>,
        stdinFile: File? = null,
        env: Map<String, String> = emptyMap(),
        timeoutSeconds: Long = 15,
    ): String {
        val pb = ProcessBuilder(listOf("node") + args).redirectErrorStream(true)
        if (stdinFile != null) pb.redirectInput(stdinFile)
        pb.environment().putAll(env)
        val process = try {
            pb.start()
        } catch (e: IOException) {
            throw AssertionError(
                "Node.js (>=20.6 or >=18.19) is required on PATH to validate 3D JS assets; install Node or configure PATH.",
                e,
            )
        }
        val outputFuture = CompletableFuture.supplyAsync {
            runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
        }
        try {
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                val partial = runCatching { outputFuture.get(2, TimeUnit.SECONDS) }.getOrDefault("")
                throw AssertionError(
                    "Node command timed out after ${timeoutSeconds}s: node ${args.joinToString(" ")}\n$partial",
                )
            }
            val output = outputFuture.get(5, TimeUnit.SECONDS)
            assertEquals("Node command failed (exit=${process.exitValue()}):\n$output", 0, process.exitValue())
            return output
        } finally {
            if (process.isAlive) process.destroyForcibly()
        }
    }

    private fun runAvatarNodeScript(
        bodyJs: String,
        env: Map<String, String> = emptyMap(),
    ): String {
        val dir = gardenAssetsDir().canonicalFile
        val script = """
            import { register } from 'node:module';
            import { pathToFileURL } from 'node:url';
            import assert from 'node:assert/strict';

            const baseDir = process.env.GARDEN_ASSETS_DIR;
            const baseUrl = pathToFileURL(baseDir + '/').href;
            const threeUrl = pathToFileURL(baseDir + '/lib/three.module.min.js').href;

            register('data:text/javascript,' + encodeURIComponent(`
              export async function resolve(specifier, ctx, next) {
                if (specifier === 'three') return { url: "${'$'}{threeUrl}", format: 'module', shortCircuit: true };
                const res = await next(specifier, ctx);
                if (res.url.startsWith("${'$'}{baseUrl}") && new URL(res.url).pathname.endsWith('.js')) {
                  return { ...res, format: 'module' };
                }
                return res;
              }
            `));

            const THREE = await import('three');

            const canvasLog = { fills: [], strokes: [], stops: [] };
            function createMockCanvas() {
              const ctx = {
                _fillStyle: '',
                _strokeStyle: '',
                get fillStyle() { return this._fillStyle; },
                set fillStyle(v) { this._fillStyle = v; if (typeof v === 'string') canvasLog.fills.push(v); },
                get strokeStyle() { return this._strokeStyle; },
                set strokeStyle(v) { this._strokeStyle = v; if (typeof v === 'string') canvasLog.strokes.push(v); },
                lineWidth: 1,
                lineCap: 'butt',
                globalAlpha: 1,
                fillRect() {},
                beginPath() {},
                moveTo() {},
                lineTo() {},
                quadraticCurveTo() {},
                ellipse() {},
                arc() {},
                fill() {},
                stroke() {},
                save() {},
                restore() {},
                clip() {},
                translate() {},
                rotate() {},
                createRadialGradient() {
                  return { addColorStop(_, c) { if (typeof c === 'string') canvasLog.stops.push(c); } };
                },
                createLinearGradient() {
                  return { addColorStop(_, c) { if (typeof c === 'string') canvasLog.stops.push(c); } };
                },
              };
              return {
                tagName: 'CANVAS',
                width: 0,
                height: 0,
                getContext: () => ctx,
                toDataURL: () => 'data:image/png;base64,AA==',
              };
            }
            globalThis.document = {
              hidden: false,
              createElement: () => createMockCanvas(),
              getElementById: () => null,
              addEventListener() {},
              removeEventListener() {},
            };

            function countGeometry(root) {
              let meshes = 0;
              let tris = 0;
              root.traverse((o) => {
                if (o.isMesh) {
                  meshes++;
                  const g = o.geometry;
                  tris += g.index ? g.index.count / 3 : g.attributes.position.count / 3;
                }
              });
              return { meshes, tris };
            }

            $bodyJs
        """.trimIndent()
        return runNode(
            args = listOf("--input-type=module", "-e", script),
            env = mapOf("GARDEN_ASSETS_DIR" to dir.absolutePath) + env,
        )
    }

    private fun assertValidEsModuleSyntax(file: File) {
        assertTrue("Expected asset file to exist: ${file.path}", file.isFile)
        runNode(listOf("--input-type=module", "--check"), stdinFile = file)
    }

    private fun assertValidClassicScriptSyntax(file: File) {
        assertTrue("Expected script file to exist: ${file.path}", file.isFile)
        runNode(listOf("--check"), stdinFile = file)
    }

    private fun parseRelativeImports(file: File): List<Pair<String, List<String>>> {
        val text = file.readText()
        val importRegex = Regex(
            """(?:^|\n)\s*(?:import|export)\s+(\{[^}]*\}|\*\s+as\s+[A-Za-z_$][A-Za-z0-9_$]*|[A-Za-z_$][A-Za-z0-9_$]*)\s+from\s+['"]([^'"]+)['"]""",
        )
        val results = mutableListOf<Pair<String, List<String>>>()
        for (match in importRegex.findAll(text)) {
            val clause = match.groupValues[1].trim()
            val spec = match.groupValues[2].trim()
            val named = mutableListOf<String>()
            val braceMatch = Regex("""\{([\s\S]*?)\}""").find(clause)
            if (braceMatch != null) {
                braceMatch.groupValues[1]
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { item ->
                        val imported = item.split(Regex("""\s+as\s+"""))[0].trim()
                        if (imported.isNotEmpty()) named.add(imported)
                    }
            }
            results.add(spec to named)
        }
        return results
    }

    private fun exportedSymbols(file: File): Set<String> {
        val text = file.readText()
        val symbols = mutableSetOf<String>()
        val declRegex = Regex("""export\s+(?:async\s+)?(?:function|class|const|let|var)\s+([A-Za-z_$][A-Za-z0-9_$]*)""")
        for (m in declRegex.findAll(text)) symbols.add(m.groupValues[1])
        val listRegex = Regex("""export\s*\{([\s\S]*?)\}""")
        for (m in listRegex.findAll(text)) {
            m.groupValues[1].split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { item ->
                val parts = item.split(Regex("""\s+as\s+"""))
                symbols.add(parts.last().trim())
            }
        }
        return symbols
    }

    @Test
    fun runNodeEnforcesTimeoutWithoutBlockingOnHangingProcess() {
        val startMs = System.currentTimeMillis()
        var timedOut = false
        try {
            runNode(args = listOf("-e", "setInterval(() => {}, 1000)"), timeoutSeconds = 1)
        } catch (e: AssertionError) {
            timedOut = e.message.orEmpty().contains("timed out after 1s")
        }
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue("Expected runNode to throw timeout AssertionError", timedOut)
        assertTrue("Timeout should terminate quickly (<6s), took ${elapsedMs}ms", elapsedMs < 6_000L)
    }

    @Test
    fun sharedHelpersAndModularAvatarFilesExportCleanlyAndStayWithinSizeBudget() {
        val dir = gardenAssetsDir()
        val texturesFile = File(dir, "textures.js")
        val gardenFile = File(dir, "garden3d.js")
        val avatarFile = File(dir, "avatar3d.js")
        val bodyFile = File(dir, "avatar_body.js")
        val outfitsFile = File(dir, "avatar_outfits.js")
        val equipFile = File(dir, "avatar_equipment.js")
        val geomFile = File(dir, "avatar_geom.js")
        val racesFile = File(dir, "avatar_races.js")
        val hairFile = File(dir, "avatar_hair.js")
        val sceneryFile = File(dir, "avatar_scenery.js")
        val viewerJsFile = File(dir, "avatar_viewer.js")

        val avatarLineCount = avatarFile.readLines().size
        assertTrue("avatar3d.js must stay modular (<500 lines), got $avatarLineCount", avatarLineCount < 500)
        val avatarSource = avatarFile.readText()
        assertFalse("avatar3d.js must not duplicate KNOWN_RACES Set", avatarSource.contains("KNOWN_RACES"))
        assertFalse("avatar3d.js must not duplicate KNOWN_HAIR_STYLES Set", avatarSource.contains("KNOWN_HAIR_STYLES"))

        val texturesExports = exportedSymbols(texturesFile)
        assertTrue("textures.js must export addGhibliOutline", "addGhibliOutline" in texturesExports)
        assertTrue("textures.js must export getSharedInkMaterial", "getSharedInkMaterial" in texturesExports)
        assertTrue("textures.js must export disposeObjectTree", "disposeObjectTree" in texturesExports)

        val gardenImports = parseRelativeImports(gardenFile).firstOrNull { it.first == "./textures.js" }
        assertNotNull("garden3d.js must import from ./textures.js", gardenImports)
        assertTrue("garden3d.js must import addGhibliOutline", "addGhibliOutline" in gardenImports!!.second)
        val gardenAvatarImport = parseRelativeImports(gardenFile).firstOrNull { it.first == "./avatar3d.js" }
        assertNotNull("garden3d.js must import createAvatarController from ./avatar3d.js", gardenAvatarImport)
        assertTrue("garden3d.js must import createAvatarController", "createAvatarController" in gardenAvatarImport!!.second)
        val gardenNavImport = parseRelativeImports(gardenFile).firstOrNull { it.first == "./garden_nav.js" }
        assertNotNull("garden3d.js must import navigation engine from ./garden_nav.js", gardenNavImport)
        assertTrue("garden3d.js must import stepAgentMotion", "stepAgentMotion" in gardenNavImport!!.second)
        assertFalse(
            "garden3d.js must not duplicate addGhibliOutline definition",
            Regex("""function\s+addGhibliOutline\s*\(""").containsMatchIn(gardenFile.readText()),
        )

        val avatarImports = parseRelativeImports(avatarFile).firstOrNull { it.first == "./textures.js" }
        assertNotNull("avatar3d.js must import from ./textures.js", avatarImports)
        assertTrue("avatar3d.js must import disposeObjectTree", "disposeObjectTree" in avatarImports!!.second)
        assertTrue("avatar3d.js must export createAvatarController", "createAvatarController" in exportedSymbols(avatarFile))

        val sceneryTexturesImport = parseRelativeImports(sceneryFile).firstOrNull { it.first == "./textures.js" }
        assertNotNull("avatar_scenery.js must import from ./textures.js", sceneryTexturesImport)
        assertTrue("avatar_scenery.js must reuse disposeObjectTree", "disposeObjectTree" in sceneryTexturesImport!!.second)
        assertTrue("avatar_scenery.js must export createSceneryController", "createSceneryController" in exportedSymbols(sceneryFile))

        for (mod in listOf(
            texturesFile,
            gardenFile,
            File(dir, "garden_nav.js"),
            avatarFile,
            bodyFile,
            outfitsFile,
            equipFile,
            geomFile,
            racesFile,
            hairFile,
            sceneryFile,
            viewerJsFile,
            File(dir, "lib/OrbitControls.js"),
            File(dir, "lib/three.module.min.js"),
        )) {
            assertValidEsModuleSyntax(mod)
        }
        assertValidClassicScriptSyntax(File(dir, "avatar_error_guard.js"))
    }

    @Test
    fun avatarViewerHtmlHasStrictOfflineImportMapCspParityAndExactAllowlistedModuleGraph() {
        val dir = gardenAssetsDir()
        val htmlFile = File(dir, "avatar_viewer.html")
        val html = htmlFile.readText()

        assertFalse("avatar_viewer.html must be 100% offline (no http://)", html.contains("http://"))
        assertFalse("avatar_viewer.html must be 100% offline (no https://)", html.contains("https://"))
        assertFalse(
            "avatar_viewer.html must not contain protocol-relative URLs",
            Regex("""(?:src|href)\s*=\s*['"]//""").containsMatchIn(html),
        )

        val scriptTagRegex = Regex("""<script([^>]*)>([\s\S]*?)</script>""")
        var importMapBody: String? = null
        val htmlScripts = mutableListOf<String>()
        for (m in scriptTagRegex.findAll(html)) {
            val attrs = m.groupValues[1]
            val body = m.groupValues[2]
            val srcMatch = Regex("""src\s*=\s*['"]([^'"]+)['"]""").find(attrs)
            if (srcMatch != null) {
                htmlScripts.add(srcMatch.groupValues[1])
                assertTrue("External script tag must have empty body", body.isBlank())
            } else {
                assertTrue(
                    "Only type=\"importmap\" may be inline under strict CSP; found <script$attrs>",
                    attrs.contains("type=\"importmap\""),
                )
                importMapBody = body
            }
        }
        assertNotNull("avatar_viewer.html must contain an importmap", importMapBody)

        val importMapJson = JSONObject(importMapBody!!)
        val threeTarget = importMapJson.getJSONObject("imports").getString("three")
        assertEquals("./lib/three.module.min.js", threeTarget)
        val digest = MessageDigest.getInstance("SHA-256").digest(importMapBody.toByteArray(Charsets.UTF_8))
        val actualHash = "sha256-${Base64.getEncoder().encodeToString(digest)}"
        assertEquals(
            "AvatarViewerAssetPolicy.IMPORTMAP_CSP_HASH drifted from avatar_viewer.html importmap",
            actualHash,
            AvatarViewerAssetPolicy.IMPORTMAP_CSP_HASH,
        )

        val visited = linkedSetOf("avatar_viewer.html")
        val queue = ArrayDeque<String>()
        for (src in htmlScripts + listOf(threeTarget)) {
            val rel = src.removePrefix("./")
            if (visited.add(rel)) queue.add(rel)
        }
        while (queue.isNotEmpty()) {
            val rel = queue.removeFirst()
            val file = File(dir, rel)
            assertTrue("Viewer asset missing on disk: $rel", file.isFile)
            assertEquals(
                "Viewer asset '$rel' is reachable from avatar_viewer.html but blocked by AvatarViewerAssetPolicy",
                "garden3d/$rel",
                AvatarViewerAssetPolicy.resolveAssetPath(
                    method = "GET",
                    scheme = "https",
                    encodedAuthority = "garden.local",
                    encodedPath = "/$rel",
                ),
            )
            if (rel.endsWith(".js") && !rel.endsWith("three.module.min.js")) {
                val baseDir = file.parentFile
                for ((spec, named) in parseRelativeImports(file)) {
                    if (spec == "three") continue
                    val targetFile = File(baseDir, spec).canonicalFile
                    val targetRel = targetFile.relativeTo(dir.canonicalFile).invariantSeparatorsPath
                    assertTrue("Imported module does not exist: $spec from $rel", targetFile.isFile)
                    val targetExports = exportedSymbols(targetFile)
                    for (sym in named) {
                        assertTrue(
                            "Symbol '$sym' imported by $rel is not exported by $targetRel",
                            sym in targetExports,
                        )
                    }
                    if (visited.add(targetRel)) queue.add(targetRel)
                }
            }
        }

        // Exact allow-list parity: no stale unused files left in ALLOWED_RELATIVE_PATHS
        assertEquals(
            "ALLOWED_RELATIVE_PATHS must exactly match reachable viewer module graph",
            visited,
            AvatarViewerAssetPolicy.ALLOWED_RELATIVE_PATHS,
        )
    }

    @Test
    fun disposalTraversalColorUpdatesPrototypeSafetyAndEquipmentHooksWorkUnderNodeEsm() {
        val starterPayload = AvatarPayloadSerializer.toViewerJson(AvatarConfig(), level = 1)
        val level42Payload = AvatarPayloadSerializer.toViewerJson(AvatarConfig(), level = 42)
        val customSkinPayload = AvatarPayloadSerializer.toViewerJson(
            AvatarConfig(baseAppearance = AvatarBaseAppearance(skinToneId = "tiefling_amethyst")),
            level = 1,
        )
        val customHairColorPayload = AvatarPayloadSerializer.toViewerJson(
            AvatarConfig(baseAppearance = AvatarBaseAppearance(hairColorId = "crimson")),
            level = 1,
        )
        val customOutfitColorPayload = AvatarPayloadSerializer.toViewerJson(
            AvatarConfig(
                baseAppearance = AvatarBaseAppearance(
                    eyeColorId = "sapphire",
                    baseOutfitStyleId = "scholar",
                    baseOutfitColorId = "cobalt",
                    accentColorId = "gold_accent",
                ),
            ),
            level = 1,
        )

        val output = runAvatarNodeScript(
            bodyJs = """
                const { addGhibliOutline, disposeObjectTree } = await import(pathToFileURL(baseDir + '/textures.js').href);
                const { createAvatarController } = await import(pathToFileURL(baseDir + '/avatar3d.js').href);

                function hasMeshColorHex(root, hex) {
                  const target = new THREE.Color(hex);
                  let found = false;
                  root.traverse((o) => {
                    if (!o.isMesh) return;
                    if (o.material?.color && !o.material.vertexColors) {
                      const c = o.material.color;
                      if (Math.abs(c.r - target.r) < 0.02 && Math.abs(c.g - target.g) < 0.02 && Math.abs(c.b - target.b) < 0.02) {
                        found = true;
                      }
                    }
                    const colAttr = o.geometry?.attributes?.color;
                    if (colAttr) {
                      for (let i = 0; i < colAttr.count; i += 3) {
                        if (
                          Math.abs(colAttr.getX(i) - target.r) < 0.02 &&
                          Math.abs(colAttr.getY(i) - target.g) < 0.02 &&
                          Math.abs(colAttr.getZ(i) - target.b) < 0.02
                        ) {
                          found = true;
                          break;
                        }
                      }
                    }
                  });
                  return found;
                }

                // 1. Direct disposeObjectTree(root, null) test: verifies tree traversal of geometries, non-shared materials & maps
                const standaloneGroup = new THREE.Group();
                const ownGeom = new THREE.BoxGeometry(1, 1, 1);
                const ownTex = new THREE.CanvasTexture(createMockCanvas());
                const sharedTex = new THREE.CanvasTexture(createMockCanvas());
                sharedTex.userData.sharedTexture = true;
                const ownMat = new THREE.MeshBasicMaterial({ map: ownTex });
                const sharedTexMat = new THREE.MeshBasicMaterial({ map: sharedTex });
                const meshA = addGhibliOutline(new THREE.Mesh(ownGeom, [ownMat, sharedTexMat]), 1.05, 0x3e2d24);
                standaloneGroup.add(meshA);

                let ownGeomDisposed = 0;
                const origOwnGeom = ownGeom.dispose.bind(ownGeom);
                ownGeom.dispose = () => { ownGeomDisposed++; origOwnGeom(); };
                let ownMatDisposed = 0;
                const origOwnMat = ownMat.dispose.bind(ownMat);
                ownMat.dispose = () => { ownMatDisposed++; origOwnMat(); };
                let ownTexDisposed = 0;
                const origOwnTex = ownTex.dispose.bind(ownTex);
                ownTex.dispose = () => { ownTexDisposed++; origOwnTex(); };
                let sharedTexDisposed = 0;
                sharedTex.dispose = () => { sharedTexDisposed++; };
                const sharedInkMat = meshA.children[0].material;
                let sharedInkDisposed = 0;
                sharedInkMat.dispose = () => { sharedInkDisposed++; };

                disposeObjectTree(standaloneGroup, null);
                assert.equal(ownGeomDisposed, 1, 'Mesh geometry must be disposed once via root.traverse');
                assert.equal(ownMatDisposed, 1, 'Non-shared mesh material must be disposed via root.traverse');
                assert.equal(ownTexDisposed, 1, 'Non-shared material.map texture must be disposed via root.traverse');
                assert.equal(sharedTexDisposed, 0, 'sharedTexture must never be disposed');
                assert.equal(sharedInkDisposed, 0, 'sharedMaterial ink must never be disposed');

                // 2. Starter payload: flat-shaded matte low-poly (ZERO CanvasTextures), level-only no-rebuild & GPU disposal spy
                const starter = JSON.parse(process.env.STARTER_JSON);
                const level42 = JSON.parse(process.env.LEVEL42_JSON);
                const ctrl = createAvatarController(THREE, null, starter);

                assert.equal(ctrl.rig.root.rotation.y, 0, 'avatar_root.rotation.y must be 0 for Garden 3D heading alignment');
                assert.ok(typeof ctrl.rig.restPose.leftLegY === 'number' && typeof ctrl.rig.restPose.rightLegY === 'number');
                assert.ok(ctrl.rig.eyesPivot && ctrl.rig.eyesPivot.children.length > 0, '3D eyesPivot must hold geometric eyes');
                assert.equal(ctrl.applyState(level42), false, 'Level-only change must not rebuild rig');

                // Verify pure flat-shaded matte style (flatShading === true and ZERO CanvasTexture maps!)
                ctrl.group.traverse((o) => {
                  if (o.isMesh && o.material) {
                    assert.equal(o.material.flatShading, true, 'All avatar materials must use flatShading: true');
                    assert.equal(o.material.map, null, 'Flat-shaded matte avatar must not use 2D CanvasTexture maps');
                  }
                });

                // Verify native 3D eye blinking animates eyesPivot.scale.y down and restores to 1
                let minEyeScaleY = 1;
                for (let f = 0; f < 120; f++) {
                  ctrl.update(0.03);
                  minEyeScaleY = Math.min(minEyeScaleY, ctrl.rig.eyesPivot.scale.y);
                }
                assert.ok(minEyeScaleY < 0.4, `Expected 3D blink to squash eyesPivot.scale.y, min=${'$'}{minEyeScaleY}`);
                assert.equal(ctrl.rig.eyesPivot.scale.y, 1, 'eyesPivot.scale.y must restore to 1 after blink');

                // Spy on EVERY unique geometry and non-shared material of the current rig before live rebuild
                const rigGeoms = new Set();
                const rigMats = new Set();
                const disposedCounts = new Map();
                function spyDispose(obj) {
                  if (disposedCounts.has(obj)) return;
                  disposedCounts.set(obj, 0);
                  const orig = obj.dispose.bind(obj);
                  obj.dispose = () => { disposedCounts.set(obj, disposedCounts.get(obj) + 1); orig(); };
                }
                ctrl.group.traverse((o) => {
                  if (o.isMesh && o.geometry) { rigGeoms.add(o.geometry); spyDispose(o.geometry); }
                  if (o.material && !o.material.userData?.sharedMaterial) { rigMats.add(o.material); spyDispose(o.material); }
                });
                assert.ok(rigGeoms.size >= 8, 'Expected >=8 distinct rig geometries');

                // 3. Individual color updates MUST trigger live rebuild, dispose prior GPU resources, and apply exact colors
                assert.equal(ctrl.applyState(JSON.parse(process.env.SKIN_JSON)), true, 'Skin color change must rebuild');
                for (const g of rigGeoms) assert.equal(disposedCounts.get(g), 1, 'Prior rig geometry leaked on applyState');
                for (const m of rigMats) assert.equal(disposedCounts.get(m), 1, 'Prior rig material leaked on applyState');
                assert.equal(hasMeshColorHex(ctrl.rig.headPivot, '#9A76B5'), true, 'Head must apply updated skinColor #9A76B5');

                assert.equal(ctrl.applyState(JSON.parse(process.env.HAIR_COLOR_JSON)), true, 'Hair color change must rebuild');
                assert.equal(hasMeshColorHex(ctrl.rig.hairGroup, '#C94B38'), true, 'Hair must apply updated hairColor #C94B38');

                assert.equal(ctrl.applyState(JSON.parse(process.env.OUTFIT_COLOR_JSON)), true, 'Outfit/eye/accent change must rebuild');
                assert.equal(hasMeshColorHex(ctrl.rig.outfitGroup, '#4D739E'), true, 'Tunic must apply updated baseOutfitColor #4D739E');
                assert.equal(hasMeshColorHex(ctrl.rig.outfitGroup, '#DDA43B'), true, 'Outfit must apply updated accentColor #DDA43B');
                assert.equal(hasMeshColorHex(ctrl.rig.eyesPivot, '#3B7CC4'), true, '3D eyes must apply updated eyeColor #3B7CC4');

                // 4. Prototype-chain safety: __proto__/valueOf/hasOwnProperty/constructor in equipment must NEVER throw or null rig
                const protoPayload = {
                  race: 'HUMAN',
                  equipment: { head: '__proto__', outfit: 'valueOf', back: 'hasOwnProperty', hand: 'constructor' },
                };
                const protoCtrl = createAvatarController(THREE, null, protoPayload);
                assert.ok(protoCtrl.rig !== null);
                protoCtrl.applyState(protoPayload);
                assert.ok(protoCtrl.rig !== null);
                assert.equal(protoCtrl.rig.headSocket.children.length, 0);
                assert.equal(protoCtrl.rig.backSocket.children.length, 0);
                assert.equal(protoCtrl.rig.handSocket.children.length, 0);
                protoCtrl.dispose();

                // 5. Corrupt direct JS colors degrade safely back to starter hexes (#F2C6A0, #5C3A28, #6A8F6B)
                ctrl.applyState({
                  race: 'INVALID_RACE_XYZ',
                  appearance: {
                    skinToneId: 'bad',
                    skinColor: 'javascript:alert(1)',
                    hairStyleId: '../bad',
                    hairColorId: 'bad',
                    hairColor: 'not-hex',
                    facialHairId: '__proto__',
                    baseOutfitColorId: 'bad',
                    baseOutfitColor: 'nope',
                  },
                });
                assert.equal(ctrl.rig.raceId, 'HUMAN');
                assert.equal(hasMeshColorHex(ctrl.rig.headPivot, '#F2C6A0'), true, 'Corrupt skinColor must degrade to #F2C6A0');
                assert.equal(hasMeshColorHex(ctrl.rig.outfitGroup, '#6A8F6B'), true, 'Corrupt baseOutfitColor must degrade to #6A8F6B');
                assert.equal(hasMeshColorHex(ctrl.rig.hairGroup, '#5C3A28'), true, 'Corrupt hairColor must degrade to #5C3A28');

                // 6. Custom #10 outfit replaces default apprentice tunic/scarf & head hairPolicy='hidden' culls hair
                let customOutfitBuilt = false;
                const eqCtrl = createAvatarController(
                  THREE,
                  null,
                  { race: 'HUMAN', equipment: { outfit: 'knight_plate', head: 'closed_helm' } },
                  {
                    equipmentRegistry: {
                      outfit: {
                        knight_plate(builder) {
                          customOutfitBuilt = true;
                          builder.rig.outfitGroup.add(
                            builder.addMesh(new THREE.BoxGeometry(0.2, 0.2, 0.2), builder.getMaterial('brass')),
                          );
                        },
                      },
                      head: {
                        closed_helm: {
                          hairPolicy: 'hidden',
                          build(builder) {
                            builder.rig.headSocket.add(
                              builder.addMesh(new THREE.BoxGeometry(0.1, 0.1, 0.1), builder.getMaterial('brass')),
                            );
                          },
                        },
                      },
                    },
                  },
                );
                assert.equal(customOutfitBuilt, true);
                assert.equal(eqCtrl.rig.scarfTailPivot.children.length, 0, 'Custom outfit must skip default apprentice scarf');
                assert.equal(eqCtrl.rig.hairGroup.children.length, 0, 'hairPolicy=hidden must cull hair');
                assert.equal(eqCtrl.rig.headSocket.children.length, 1);
                eqCtrl.dispose();

                // 5b. Verify WALK, WAVE, and CELEBRATE animations for living 3D Garden Hero (#11)
                ctrl.applyState({ race: 'ELF', gender: 'FEMININE', equipment: { hand: 'hand_iron_greatsword' } });
                ctrl.setMode('WALK');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  Math.abs(ctrl.rig.leftLegPivot.rotation.x - ctrl.rig.rightLegPivot.rotation.x) > 0.05,
                  'WALK mode must stride left/right legs in opposition',
                );
                ctrl.setMode('IDLE');
                ctrl.triggerEmote('WAVE');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  ctrl.rig.leftArmPivot.rotation.z < ctrl.rig.restPose.leftArmZ - 0.5,
                  'WAVE emote must raise left arm overhead to greet',
                );
                ctrl.triggerEmote('CELEBRATE');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  ctrl.rig.pelvisPivot.position.y > ctrl.rig.restPose.pelvisY + 0.02,
                  'CELEBRATE emote must perform joyful jump',
                );

                ctrl.dispose();
                assert.equal(ctrl.group.children.length, 0);
                console.log('DISPOSAL_AND_CONTRACT_OK');
            """.trimIndent(),
            env = mapOf(
                "STARTER_JSON" to starterPayload,
                "LEVEL42_JSON" to level42Payload,
                "SKIN_JSON" to customSkinPayload,
                "HAIR_COLOR_JSON" to customHairColorPayload,
                "OUTFIT_COLOR_JSON" to customOutfitColorPayload,
            ),
        )
        assertTrue(output.contains("DISPOSAL_AND_CONTRACT_OK"))
    }

    @Test
    fun allRaceGenderHairOutfitAndFacialHairCombosStayWithinBudgetAndParallelTransportIsTwistFree() {
        val racePayloads = JSONArray().apply {
            for (race in AvatarCatalog.races) {
                val cfg = AvatarCatalog.switchRaceWithDefaults(AvatarConfig(), race)
                put(AvatarPayloadSerializer.toViewerJsonObject(cfg, level = 1))
            }
        }.toString()
        val genderIds = JSONArray(AvatarCatalog.genders.map { it.id }).toString()
        val hairIds = JSONArray(AvatarCatalog.hairStyles.map { it.id }).toString()
        val facialHairIds = JSONArray(AvatarCatalog.facialHairStyles.map { it.id }).toString()
        val outfitStyleIds = JSONArray(AvatarCatalog.baseOutfitStyles.map { it.id }).toString()

        val output = runAvatarNodeScript(
            bodyJs = """
                const { computeParallelTransportFrames } = await import(pathToFileURL(baseDir + '/avatar_geom.js').href);
                const { createAvatarController } = await import(pathToFileURL(baseDir + '/avatar3d.js').href);

                // 1. Verify parallel transport eliminates mid-tube frame twist on Orc tusks (symmetrically) and Kitsune tail tip
                const leftTusk = [[-0.046, 0.100, 0.142], [-0.056, 0.126, 0.164], [-0.060, 0.158, 0.168]];
                const rightTusk = [[0.046, 0.100, 0.142], [0.056, 0.126, 0.164], [0.060, 0.158, 0.168]];
                const kitsuneTip = [[0.40, 0.26, -0.102], [0.38, 0.37, -0.05], [0.34, 0.45, -0.01], [0.30, 0.51, 0.01]];
                for (const [name, pts] of [['leftTusk', leftTusk], ['rightTusk', rightTusk], ['kitsuneTip', kitsuneTip]]) {
                  const frames = computeParallelTransportFrames(THREE, pts);
                  for (let i = 1; i < frames.length; i++) {
                    const dot = frames[i - 1].side.dot(frames[i].side);
                    assert.ok(dot > 0.7, `${'$'}{name} ring ${'$'}{i} twisted unexpectedly: dot=${'$'}{dot}`);
                  }
                }
                const lFrames = computeParallelTransportFrames(THREE, leftTusk);
                const rFrames = computeParallelTransportFrames(THREE, rightTusk);
                const lDot = lFrames[1].side.dot(lFrames[2].side);
                const rDot = rFrames[1].side.dot(rFrames[2].side);
                assert.ok(Math.abs(lDot - rDot) < 0.01, `Orc tusks must twist symmetrically: L=${'$'}{lDot}, R=${'$'}{rDot}`);

                // 2. Verify all 12 race x gender combos have distinct silhouettes, features, animations & budgets
                const racePayloads = JSON.parse(process.env.RACE_PAYLOADS);
                const genderIds = JSON.parse(process.env.GENDER_IDS);
                const hairIds = JSON.parse(process.env.HAIR_IDS);
                const facialHairIds = JSON.parse(process.env.FACIAL_HAIR_IDS);
                const outfitStyleIds = JSON.parse(process.env.OUTFIT_STYLE_IDS);
                const ctrl = createAvatarController(THREE, null, racePayloads[0]);
                const metricsByRace = {};

                for (const payload of racePayloads) {
                  let mascShoulderX = 0;
                  let femShoulderX = 0;
                  for (const gId of genderIds) {
                    const p = { ...payload, gender: gId };
                    ctrl.applyState(p);
                    assert.equal(ctrl.rig.gender, gId);
                    assert.equal(ctrl.rig.root.rotation.y, 0, `${'$'}{payload.race}/${'$'}{gId} avatar_root.rotation.y must be 0`);
                    const { meshes, tris } = countGeometry(ctrl.group);
                    assert.ok(meshes > 0 && meshes < 25, `${'$'}{payload.race}/${'$'}{gId} mesh budget: ${'$'}{meshes}`);
                    assert.ok(tris > 0 && tris < 2500, `${'$'}{payload.race}/${'$'}{gId} tri budget: ${'$'}{tris}`);
                    if (gId === 'MASCULINE') {
                      mascShoulderX = Math.abs(ctrl.rig.leftArmPivot.position.x);
                      metricsByRace[payload.race] = {
                        meshes,
                        tris,
                        headProfile: ctrl.rig.headProfile,
                        bodyScaleX: ctrl.rig.root.scale.x,
                        bodyScaleY: ctrl.rig.root.scale.y,
                        raceFeatures: Array.from(ctrl.rig.raceFeatures),
                        hasTail: Boolean(ctrl.rig.tailPivot),
                        hasEarsPivot: Boolean(ctrl.rig.earsPivot),
                      };
                    } else {
                      femShoulderX = Math.abs(ctrl.rig.leftArmPivot.position.x);
                    }
                    if (payload.race === 'KITSUNE' || payload.race === 'TIEFLING') {
                      assert.ok(ctrl.rig.tailPivot);
                      const startYaw = ctrl.rig.tailPivot.rotation.y;
                      let moved = false;
                      for (let f = 0; f < 30; f++) {
                        ctrl.update(0.05);
                        if (Math.abs(ctrl.rig.tailPivot.rotation.y - startYaw) > 0.01) moved = true;
                      }
                      assert.equal(moved, true, `${'$'}{payload.race}/${'$'}{gId} tailPivot must animate`);
                    }
                  }
                  assert.ok(
                    femShoulderX < mascShoulderX,
                    `${'$'}{payload.race}: FEMININE shoulder offset (${'$'}{femShoulderX}) must be narrower than MASCULINE (${'$'}{mascShoulderX})`,
                  );
                }

                // All 6 species use 6 distinct cranial geometries!
                assert.equal(new Set(Object.values(metricsByRace).map((m) => m.headProfile)).size, 6);
                assert.ok(metricsByRace.ELF.bodyScaleY > metricsByRace.HUMAN.bodyScaleY);
                assert.ok(metricsByRace.ELF.raceFeatures.includes('elf_ears'));
                assert.ok(metricsByRace.DWARF.bodyScaleY < metricsByRace.HUMAN.bodyScaleY);
                assert.ok(metricsByRace.DWARF.bodyScaleX > metricsByRace.HUMAN.bodyScaleX);
                assert.ok(metricsByRace.DWARF.raceFeatures.includes('dwarf_beard'));
                assert.ok(metricsByRace.ORC.bodyScaleX > metricsByRace.HUMAN.bodyScaleX);
                assert.ok(metricsByRace.ORC.raceFeatures.includes('orc_tusks'));
                assert.ok(metricsByRace.KITSUNE.raceFeatures.includes('kitsune_ears'));
                assert.ok(metricsByRace.KITSUNE.raceFeatures.includes('kitsune_tail'));
                assert.equal(metricsByRace.KITSUNE.hasEarsPivot, true);
                assert.ok(metricsByRace.TIEFLING.raceFeatures.includes('tiefling_horns'));
                assert.ok(metricsByRace.TIEFLING.raceFeatures.includes('tiefling_tail'));

                // 3. Verify all 10 hairstyles, 4 facial hairs & 4 base outfit styles produce distinct geometry & stay within budget
                let maxMeshes = 0;
                let maxTris = 0;
                const facialTris = new Map();
                const outfitTris = new Map();
                const hairTris = new Map();

                for (const payload of racePayloads) {
                  for (const gId of genderIds) {
                    for (const hId of hairIds) {
                      for (const oId of outfitStyleIds) {
                        const fId = payload.race === 'DWARF' || payload.race === 'TIEFLING' ? 'dwarf_braided' : 'none';
                        const next = {
                          ...payload,
                          gender: gId,
                          appearance: { ...payload.appearance, hairStyleId: hId, facialHairId: fId, baseOutfitStyleId: oId },
                        };
                        ctrl.applyState(next);
                        const { meshes, tris } = countGeometry(ctrl.group);
                        maxMeshes = Math.max(maxMeshes, meshes);
                        maxTris = Math.max(maxTris, tris);
                        assert.ok(meshes < 25, `${'$'}{payload.race}/${'$'}{gId}/${'$'}{hId}/${'$'}{oId} exceeded 25 meshes: ${'$'}{meshes}`);
                        assert.ok(tris < 2500, `${'$'}{payload.race}/${'$'}{gId}/${'$'}{hId}/${'$'}{oId} exceeded 2500 tris: ${'$'}{tris}`);
                        if (payload.race === 'HUMAN' && gId === 'MASCULINE' && oId === 'traveler') {
                          hairTris.set(hId, countGeometry(ctrl.rig.hairGroup).tris);
                        }
                        if (payload.race === 'HUMAN' && gId === 'MASCULINE' && hId === 'none') {
                          outfitTris.set(oId, countGeometry(ctrl.rig.outfitGroup).tris + countGeometry(ctrl.rig.scarfTailPivot).tris);
                        }
                      }
                    }
                  }
                }
                for (const fId of facialHairIds) {
                  ctrl.applyState({ race: 'HUMAN', gender: 'MASCULINE', appearance: { hairStyleId: 'none', facialHairId: fId } });
                  facialTris.set(fId, countGeometry(ctrl.rig.facialHairGroup).tris);
                }
                assert.equal(hairTris.get('none'), 0);
                assert.equal(hairTris.size, 10);
                assert.ok(Array.from(hairTris.entries()).filter(([k, v]) => k !== 'none' && v > 0).length === 9);
                assert.equal(facialTris.get('none'), 0);
                assert.equal(new Set(facialTris.values()).size, 4, 'All 4 facial hair options must produce distinct geometry');
                assert.equal(new Set(outfitTris.values()).size, 4, 'All 4 base outfit styles must produce distinct geometry');

                // 4. Verify all 30 3D equipment pieces across 6 races x 2 genders stay within budget, animate auras & dispose cleanly
                const { EQUIPMENT_REGISTRY } = await import(pathToFileURL(baseDir + '/avatar_equipment.js').href);
                const kotlinEquipIds = JSON.parse(process.env.EQUIPMENT_BY_SLOT);
                for (const slot of ['head', 'outfit', 'back', 'hand']) {
                  assert.deepEqual(
                    Object.keys(EQUIPMENT_REGISTRY[slot]).sort(),
                    kotlinEquipIds[slot].slice().sort(),
                    `JS EQUIPMENT_REGISTRY.${'$'}{slot} drifted from Kotlin AvatarCatalog`,
                  );
                }

                const eqSets = [
                  { head: 'head_feather_hat', outfit: 'outfit_guild_coat', back: 'back_traveler_cloak', hand: 'hand_lantern' },
                  { head: 'head_star_circlet', outfit: 'outfit_guild_coat', back: 'back_hero_aura', hand: 'hand_lantern' },
                  { head: 'head_horned_helm', outfit: 'outfit_vanguard_plate', back: 'back_war_mantle', hand: 'hand_iron_greatsword' },
                  { head: 'head_ranger_hood', outfit: 'outfit_windrunner_garb', back: 'back_quiver_cape', hand: 'hand_recurve_bow' },
                  { head: 'head_laurel_crown', outfit: 'outfit_sentinel_armor', back: 'back_guardian_pauldron', hand: 'hand_kite_shield' },
                  { head: 'head_mage_hat', outfit: 'outfit_archmage_robes', back: 'back_floating_grimoire', hand: 'hand_arcane_staff' },
                  { head: 'head_zen_halo', outfit: 'outfit_temple_vestments', back: 'back_spirit_orbs', hand: 'hand_lotus_staff' },
                  { head: 'head_royal_crown', outfit: 'outfit_regal_regalia', back: 'back_royal_cape', hand: 'hand_royal_lute' },
                ];
                for (const payload of racePayloads) {
                  for (const gId of genderIds) {
                    for (const eq of eqSets) {
                      ctrl.applyState({ ...payload, gender: gId, equipment: eq });
                      const { meshes, tris } = countGeometry(ctrl.group);
                      maxMeshes = Math.max(maxMeshes, meshes);
                      maxTris = Math.max(maxTris, tris);
                      assert.ok(meshes < 25, `${'$'}{payload.race}/${'$'}{gId}/${'$'}{eq.outfit} exceeded 25 meshes: ${'$'}{meshes}`);
                      assert.ok(tris < 2500, `${'$'}{payload.race}/${'$'}{gId}/${'$'}{eq.outfit} exceeded 2500 tris: ${'$'}{tris}`);
                      ctrl.group.traverse((o) => {
                        if (o.isMesh && o.material) {
                          assert.equal(o.material.flatShading, true, 'All equipment materials must use flatShading: true');
                          assert.equal(o.material.map, null, 'All equipment materials must stay texture-free matte');
                        }
                      });
                    }
                  }
                }
                // Verify auraPivot animates on floating auras & grimoire
                ctrl.applyState({ race: 'HUMAN', gender: 'FEMININE', equipment: { back: 'back_hero_aura' } });
                assert.ok(ctrl.rig.auraPivot, 'back_hero_aura must attach auraPivot');
                const startAuraZ = ctrl.rig.auraPivot.rotation.z;
                ctrl.update(0.1);
                assert.ok(ctrl.rig.auraPivot.rotation.z !== startAuraZ, 'auraPivot must animate in update()');

                // 5. Verify cross-race integration stress combos, framed hair policy & dynamic armed arm poses!
                ctrl.applyState({ race: 'HUMAN', gender: 'MASCULINE', equipment: { hand: null } });
                const restRightArmX = ctrl.rig.rightArmPivot.rotation.x;
                ctrl.applyState({ race: 'HUMAN', gender: 'MASCULINE', equipment: { hand: 'hand_iron_greatsword' } });
                assert.ok(
                  ctrl.rig.rightArmPivot.rotation.x < restRightArmX - 0.20,
                  'Equipping a hand weapon must raise rightArmPivot into armed grip pose',
                );

                const stressCombos = [
                  { race: 'TIEFLING', gender: 'FEMININE', appearance: { hairStyleId: 'swept_long' }, equipment: { head: 'head_horned_helm', outfit: 'outfit_vanguard_plate', back: 'back_royal_cape', hand: 'hand_iron_greatsword' } },
                  { race: 'KITSUNE', gender: 'FEMININE', appearance: { hairStyleId: 'twin_braids' }, equipment: { head: 'head_mage_hat', outfit: 'outfit_archmage_robes', back: 'back_traveler_cloak', hand: 'hand_arcane_staff' } },
                  { race: 'DWARF', gender: 'MASCULINE', appearance: { hairStyleId: 'braided_crest', facialHairId: 'dwarf_braided' }, equipment: { head: 'head_ranger_hood', outfit: 'outfit_sentinel_armor', back: 'back_guardian_pauldron', hand: 'hand_kite_shield' } },
                  { race: 'ELF', gender: 'FEMININE', appearance: { hairStyleId: 'swept_long' }, equipment: { head: 'head_feather_hat', outfit: 'outfit_windrunner_garb', back: 'back_quiver_cape', hand: 'hand_recurve_bow' } },
                ];
                for (const combo of stressCombos) {
                  ctrl.applyState(combo);
                  const { meshes, tris } = countGeometry(ctrl.group);
                  maxMeshes = Math.max(maxMeshes, meshes);
                  maxTris = Math.max(maxTris, tris);
                  assert.ok(meshes < 25, `Stress combo ${'$'}{combo.race}/${'$'}{combo.equipment.head} exceeded 25 meshes: ${'$'}{meshes}`);
                  assert.ok(tris < 2500, `Stress combo ${'$'}{combo.race}/${'$'}{combo.equipment.head} exceeded 2500 tris: ${'$'}{tris}`);
                  assert.ok(countGeometry(ctrl.rig.hairGroup).tris > 0, 'Framed hair under hat/hood/helm must preserve hair locks');
                  assert.equal(ctrl.rig.headCoversCrown, true, 'Crown-covering headgear must flag rig.headCoversCrown');
                }

                // 5b. Verify WALK, WAVE, and CELEBRATE animations for living 3D Garden Hero (#11)
                ctrl.applyState({ race: 'ELF', gender: 'FEMININE', equipment: { hand: 'hand_iron_greatsword' } });
                ctrl.setMode('WALK');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  Math.abs(ctrl.rig.leftLegPivot.rotation.x - ctrl.rig.rightLegPivot.rotation.x) > 0.05,
                  'WALK mode must stride left/right legs in opposition',
                );
                ctrl.setMode('IDLE');
                ctrl.triggerEmote('WAVE');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  ctrl.rig.leftArmPivot.rotation.z < ctrl.rig.restPose.leftArmZ - 0.5,
                  'WAVE emote must raise left arm overhead to greet',
                );
                ctrl.triggerEmote('CELEBRATE');
                ctrl.update(0.1);
                ctrl.update(0.1);
                assert.ok(
                  ctrl.rig.pelvisPivot.position.y > ctrl.rig.restPose.pelvisY + 0.02,
                  'CELEBRATE emote must perform joyful jump',
                );

                ctrl.dispose();

                // 6. Verify Middle-earth 3D scenery: 5 grounds x 4 backdrops parity, budget (<20 meshes, <2500 tris), animation & disposal
                const { GROUND_BUILDERS, BACKDROP_PRESETS, createSceneryController } = await import(pathToFileURL(baseDir + '/avatar_scenery.js').href);
                const kotlinGrounds = JSON.parse(process.env.GROUND_IDS);
                const kotlinBackdrops = JSON.parse(process.env.BACKDROP_IDS);
                assert.deepEqual(Object.keys(GROUND_BUILDERS).sort(), kotlinGrounds.slice().sort(), 'JS GROUND_BUILDERS drifted from Kotlin AvatarCatalog');
                assert.deepEqual(Object.keys(BACKDROP_PRESETS).sort(), kotlinBackdrops.slice().sort(), 'JS BACKDROP_PRESETS drifted from Kotlin AvatarCatalog');

                const mockScene = new THREE.Scene();
                const mockLights = {
                  hemiLight: new THREE.HemisphereLight(),
                  keyLight: new THREE.DirectionalLight(),
                  fillLight: new THREE.DirectionalLight(),
                  rimLight: new THREE.DirectionalLight(),
                };
                const scenery = createSceneryController(THREE, mockScene, mockLights);
                let maxSceneMeshes = 0;
                let maxSceneTris = 0;
                for (const gId of kotlinGrounds) {
                  for (const bId of kotlinBackdrops) {
                    scenery.applyState({ groundStyleId: gId, backdropStyleId: bId });
                    assert.equal(scenery.groundStyleId, gId);
                    assert.equal(scenery.backdropStyleId, bId);
                    const { meshes, tris } = countGeometry(scenery.root);
                    maxSceneMeshes = Math.max(maxSceneMeshes, meshes);
                    maxSceneTris = Math.max(maxSceneTris, tris);
                    assert.ok(meshes < 20, `Scenery ${'$'}{gId}/${'$'}{bId} exceeded 20 meshes: ${'$'}{meshes}`);
                    assert.ok(tris < 2500, `Scenery ${'$'}{gId}/${'$'}{bId} exceeded 2500 tris: ${'$'}{tris}`);
                    scenery.root.traverse((o) => {
                      if (o.isMesh && o.material) {
                        assert.equal(o.material.map, null, 'Scenery materials must remain 100% texture-free offline');
                      }
                    });
                  }
                }
                // Corrupt/unknown scenery IDs safely degrade to defaults
                scenery.applyState({ groundStyleId: '__proto__', backdropStyleId: 'bad_sky' });
                assert.equal(scenery.groundStyleId, 'shire_hill');
                assert.equal(scenery.backdropStyleId, 'mountain_dawn');

                // Night fireflies + clouds animate cleanly and dispose() clears the scene
                scenery.applyState({ groundStyleId: 'lothlorien_glade', backdropStyleId: 'middle_earth_night' });
                scenery.update(0.1);
                scenery.dispose();
                assert.equal(mockScene.children.length, 0, 'scenery.dispose() must detach root from scene');
                assert.equal(mockScene.fog, null, 'scenery.dispose() must clear scene.fog');

                console.log(JSON.stringify({ maxMeshes, maxTris, maxSceneMeshes, maxSceneTris }));
            """.trimIndent(),
            env = mapOf(
                "RACE_PAYLOADS" to racePayloads,
                "GENDER_IDS" to genderIds,
                "HAIR_IDS" to hairIds,
                "FACIAL_HAIR_IDS" to facialHairIds,
                "OUTFIT_STYLE_IDS" to outfitStyleIds,
                "GROUND_IDS" to JSONArray(AvatarCatalog.groundStyles.map { it.id }).toString(),
                "BACKDROP_IDS" to JSONArray(AvatarCatalog.backdropStyles.map { it.id }).toString(),
                "EQUIPMENT_BY_SLOT" to JSONObject().apply {
                    for (slot in AvatarSlot.entries) {
                        put(slot.jsonKey, JSONArray(AvatarCatalog.equipmentForSlot(slot).map { it.id }))
                    }
                }.toString(),
            ),
        )
        assertTrue("Expected budget JSON output, got: $output", output.contains("maxTris"))
    }

    @Test
    fun avatarViewerAndErrorGuardExecuteCleanlyAtRuntimeUnderNodeEsm() {
        val kitsuneJson = AvatarPayloadSerializer.toViewerJson(
            AvatarCatalog.switchRaceWithDefaults(AvatarConfig(), AvatarRace.KITSUNE),
            level = 3,
        )
        val dir = gardenAssetsDir().canonicalFile
        val guardSource = File(dir, "avatar_error_guard.js").readText()

        val output = runAvatarNodeScript(
            bodyJs = """
                import vm from 'node:vm';

                // 1. Execute avatar_error_guard.js in a controlled window sandbox and verify deduplicated error reporting
                const guardListeners = {};
                const guardErrors = [];
                const guardWin = {
                  AndroidAvatar: { onWebGLError(r) { guardErrors.push(r); } },
                  addEventListener(type, fn) { (guardListeners[type] ||= []).push(fn); },
                };
                vm.runInNewContext(process.env.GUARD_SOURCE, { window: guardWin });
                assert.equal(typeof guardWin.__notifyAvatarError, 'function');
                guardListeners.error[0]({ message: 'boom' });
                guardListeners.unhandledrejection[0]({ reason: 'second_ignored' });
                assert.deepEqual(guardErrors, ['win_err: boom'], 'Error guard must report only once');

                // 2. Execute avatar_viewer.js with a minimal DOM/WebGLRenderer stub (testing bridge boot, pause, contextlost & dispose)
                const winListeners = new Map();
                const docListeners = new Map();
                const domListeners = new Map();
                let rafCounter = 1;
                const activeRafs = new Map();
                let renderCalls = 0;
                let rendererDisposed = 0;
                let readyCalls = 0;
                const bridgeErrors = [];
                let initialStateReads = 0;

                const fakeCanvas = {
                  style: {},
                  clientWidth: 320,
                  clientHeight: 240,
                  tabIndex: 0,
                  focus() {},
                  getRootNode: () => globalThis.document,
                  get ownerDocument() { return globalThis.document; },
                  setPointerCapture() {},
                  releasePointerCapture() {},
                  getBoundingClientRect: () => ({ left: 0, top: 0, width: 320, height: 240 }),
                  addEventListener(t, fn) { (domListeners.get(t) || domListeners.set(t, []).get(t)).push(fn); },
                  removeEventListener(t, fn) {
                    const arr = domListeners.get(t);
                    if (arr) domListeners.set(t, arr.filter((x) => x !== fn));
                  },
                  remove() {},
                };

                // Patch WebGLRenderer constructor for headless Node
                const fakeRenderer = {
                  domElement: fakeCanvas,
                  shadowMap: { enabled: false },
                  outputColorSpace: '',
                  setPixelRatio() {},
                  setSize() {},
                  render() { renderCalls++; },
                  dispose() { rendererDisposed++; },
                };

                const containerEl = {
                  clientWidth: 320,
                  clientHeight: 240,
                  appendChild() {},
                };
                const hintEl = { style: { opacity: '1' } };
                const paperEl = { style: { backgroundImage: '' } };

                globalThis.window = {
                  devicePixelRatio: 2,
                  addEventListener(t, fn) { (winListeners.get(t) || winListeners.set(t, []).get(t)).push(fn); },
                  removeEventListener(t, fn) {
                    const arr = winListeners.get(t);
                    if (arr) winListeners.set(t, arr.filter((x) => x !== fn));
                  },
                  AndroidAvatar: {
                    getInitialAvatarState() { initialStateReads++; return process.env.KITSUNE_JSON; },
                    onSceneReady() { readyCalls++; },
                    onWebGLError(r) { bridgeErrors.push(r); },
                  },
                };
                globalThis.document = {
                  hidden: false,
                  createElement: () => createMockCanvas(),
                  getElementById: (id) => (id === 'canvas-container' ? containerEl : id === 'hint' ? hintEl : id === 'paper-grain' ? paperEl : null),
                  addEventListener(t, fn) { (docListeners.get(t) || docListeners.set(t, []).get(t)).push(fn); },
                  removeEventListener(t, fn) {
                    const arr = docListeners.get(t);
                    if (arr) docListeners.set(t, arr.filter((x) => x !== fn));
                  },
                };
                globalThis.requestAnimationFrame = (fn) => { const id = rafCounter++; activeRafs.set(id, fn); return id; };
                globalThis.cancelAnimationFrame = (id) => { activeRafs.delete(id); };
                globalThis.performance = { now: () => 100 };

                // Stub THREE.WebGLRenderer via dynamic module hook for avatar_viewer.js
                const stubUrl = 'data:text/javascript,' + encodeURIComponent(`
                  export async function resolve(specifier, ctx, next) {
                    if (specifier === 'three') return { url: 'virtual:three-stub', format: 'module', shortCircuit: true };
                    return next(specifier, ctx);
                  }
                  export async function load(url, ctx, next) {
                    if (url === 'virtual:three-stub') {
                      return {
                        format: 'module',
                        shortCircuit: true,
                        source: 'export * from ' + JSON.stringify('${'$'}{threeUrl}') + '; export class WebGLRenderer { constructor() { return globalThis.__fakeRenderer; } }',
                      };
                    }
                    return next(url, ctx);
                  }
                `);
                globalThis.__fakeRenderer = fakeRenderer;
                register(stubUrl);

                await import(pathToFileURL(baseDir + '/avatar_viewer.js').href);

                assert.deepEqual(bridgeErrors, [], `Unexpected viewer init error: ${'$'}{bridgeErrors.join('; ')}`);
                assert.equal(initialStateReads, 1, 'avatar_viewer.js must read initial bridge state once before first build');
                assert.equal(readyCalls, 1, 'onSceneReady must fire once on init');
                assert.ok(renderCalls >= 1);
                assert.equal(activeRafs.size, 1, 'RAF loop must start after init');

                // Live JSON update + malformed JSON no-throw
                globalThis.window.updateAvatarState(process.env.KITSUNE_JSON);
                globalThis.window.updateAvatarState('{not valid json');

                // External pause & visibilitychange stop/restart RAF
                globalThis.window.setAvatarPaused(true);
                assert.equal(activeRafs.size, 0);
                globalThis.window.setAvatarPaused(false);
                assert.equal(activeRafs.size, 1);
                globalThis.document.hidden = true;
                docListeners.get('visibilitychange')[0]();
                assert.equal(activeRafs.size, 0);
                globalThis.document.hidden = false;
                docListeners.get('visibilitychange')[0]();
                assert.equal(activeRafs.size, 1);

                // webglcontextlost calls preventDefault and reports webglcontextlost
                let prevented = false;
                domListeners.get('webglcontextlost')[0]({ preventDefault() { prevented = true; } });
                assert.equal(prevented, true);
                assert.deepEqual(bridgeErrors, ['webglcontextlost']);
                assert.equal(activeRafs.size, 0);

                // disposeAvatarScene cleans up renderer and removes window/document/canvas listeners
                globalThis.window.disposeAvatarScene();
                assert.equal(rendererDisposed, 1);
                assert.equal((winListeners.get('resize') || []).length, 0);
                assert.equal((docListeners.get('visibilitychange') || []).length, 0);
                assert.equal((domListeners.get('webglcontextlost') || []).length, 0);
                console.log('VIEWER_RUNTIME_OK');
            """.trimIndent(),
            env = mapOf(
                "GUARD_SOURCE" to guardSource,
                "KITSUNE_JSON" to kitsuneJson,
            ),
        )
        assertTrue(output.contains("VIEWER_RUNTIME_OK"))
    }

    @Test
    fun gardenNavSimulationPreventsDeadlocksAndObstacleClipping() {
        val output = runAvatarNodeScript(
            bodyJs = """
                const nav = await import(pathToFileURL(baseDir + '/garden_nav.js').href);

                function buildPlanterObstacles(n) {
                  const obs = [{ x: -2.25, z: 1.85, r: 0.42 }]; // daily gift
                  for (let i = 0; i < n; i++) {
                    const frac = n === 1 ? 0.5 : i / (n - 1);
                    const angle = Math.PI * 0.78 + (Math.PI * 0.22 - Math.PI * 0.78) * frac;
                    const rad = 3.65 + (i % 2) * 0.42;
                    obs.push({ x: Math.cos(angle) * rad, z: Math.sin(angle) * rad + 0.25, r: 0.56 });
                  }
                  return obs;
                }

                // Deterministic PRNG for repeatable 60s simulation
                let seed = 424242;
                const rng = () => {
                  seed = (seed * 1664525 + 1013904223) >>> 0;
                  return seed / 0x100000000;
                };

                for (const habitCount of [0, 3, 8]) {
                  const dyn = buildPlanterObstacles(habitCount);
                  const hero = {
                    mode: 'IDLE',
                    timer: 0.8,
                    nodeIdx: 1,
                    reserved: -1,
                    diverge: false,
                    walkRunSec: 0,
                    maxWalkSec: 0,
                    visited: new Set([1]),
                    nav: { x: -1.75, z: 2.52, path: [], walkElapsed: 0, stallTimer: 0, anchorX: -1.75, anchorZ: 2.52 },
                  };
                  const fox = {
                    mode: 'IDLE',
                    timer: 0.4,
                    nodeIdx: 5,
                    reserved: -1,
                    diverge: false,
                    walkRunSec: 0,
                    maxWalkSec: 0,
                    visited: new Set([5]),
                    nav: { x: 2.05, z: 2.15, path: [], walkElapsed: 0, stallTimer: 0, anchorX: 2.05, anchorZ: 2.15 },
                  };

                  let socialCooldown = 4.0;
                  let socialCount = 0;
                  let minHeroFoxDist = Infinity;
                  const dt = 1 / 60;

                  for (let frame = 0; frame < 3600; frame++) {
                    if (socialCooldown > 0) socialCooldown = Math.max(0, socialCooldown - dt);

                    // Inject stressful user ground taps into pond, rock, and right on top of Hero!
                    if (frame === 450 || frame === 1500 || frame === 2600) {
                      const target = frame === 450 ? { x: 0.0, z: -0.35 } : frame === 1500 ? { x: 3.55, z: 0.55 } : { x: hero.nav.x, z: hero.nav.z };
                      fox.nav.path = nav.planPathToPoint(fox.nav, target.x, target.z, { dynamicObstacles: dyn, otherPos: hero.nav, minOtherSep: 1.32 });
                      fox.nav.walkElapsed = 0; fox.nav.stallTimer = 0; fox.nav.anchorX = fox.nav.x; fox.nav.anchorZ = fox.nav.z;
                      fox.mode = 'WALK';
                    }

                    if (nav.shouldTriggerSocialGreeting({
                      heroVisible: true, foxVisible: true, heroPos: hero.nav, foxPos: fox.nav,
                      heroMode: hero.mode, foxMode: fox.mode, socialCooldown,
                    })) {
                      socialCooldown = nav.SOCIAL_COOLDOWN_SEC;
                      socialCount++;
                      hero.mode = 'SOCIAL'; hero.timer = 2.0; hero.nav.path = []; hero.reserved = -1; hero.diverge = true; hero.walkRunSec = 0;
                      fox.mode = 'SOCIAL'; fox.timer = 2.0; fox.nav.path = []; fox.reserved = -1; fox.diverge = true; fox.walkRunSec = 0;
                    }

                    for (const [self, other, speed] of [[fox, hero, 1.05], [hero, fox, 0.78]]) {
                      if (self.mode === 'SOCIAL') {
                        self.timer -= dt;
                        if (self.timer <= 0) { self.mode = 'IDLE'; self.timer = 0.4; }
                      } else if (self.mode === 'WALK') {
                        self.walkRunSec += dt;
                        if (self.walkRunSec > self.maxWalkSec) self.maxWalkSec = self.walkRunSec;
                        const res = nav.stepAgentMotion(self.nav, dt, { speed, dynamicObstacles: dyn, otherPos: other.nav, arriveRadius: 0.22 });
                        if (res.arrived || res.stalled) {
                          self.nodeIdx = nav.nearestPromenadeNode(res.x, res.z, dyn);
                          self.visited.add(self.nodeIdx);
                          self.reserved = -1;
                          self.mode = 'IDLE';
                          self.walkRunSec = 0;
                          self.timer = 1.2 + rng() * 1.0;
                        }
                      } else {
                        self.timer -= dt;
                        if (self.timer <= 0) {
                          const nextIdx = nav.pickScenicNode(self.nav, other.nav, self.nodeIdx, {
                            dynamicObstacles: dyn, reservedNodeIdx: other.reserved,
                            divergeFromPos: self.diverge ? other.nav : null, rng,
                          });
                          self.diverge = false;
                          self.nav.path = nav.planPromenadePath(nav.nearestPromenadeNode(self.nav.x, self.nav.z, dyn), nextIdx, dyn, other.nav);
                          self.nav.walkElapsed = 0; self.nav.stallTimer = 0; self.nav.anchorX = self.nav.x; self.nav.anchorZ = self.nav.z;
                          self.reserved = nextIdx;
                          self.mode = 'WALK';
                          self.walkRunSec = 0;
                        }
                      }
                    }

                    // Strict per-frame invariants for both agents
                    for (const [label, a] of [['hero', hero.nav], ['fox', fox.nav]]) {
                      assert.ok(nav.pondDistNorm(a.x, a.z) >= 1.18, `${'$'}{label} entered pond at frame ${'$'}{frame} (habits=${'$'}{habitCount})`);
                      assert.ok(Math.hypot(a.x, a.z) <= nav.MAX_WALK_RADIUS + 0.05, `${'$'}{label} left island at frame ${'$'}{frame}`);
                      for (const o of nav.STATIC_OBSTACLES) {
                        const d = Math.hypot(a.x - o.x, a.z - o.z);
                        assert.ok(d >= o.r + 0.24, `${'$'}{label} clipped static obstacle ${'$'}{o.id}: d=${'$'}{d.toFixed(2)}`);
                      }
                      for (const o of dyn) {
                        const d = Math.hypot(a.x - o.x, a.z - o.z);
                        assert.ok(d >= o.r + 0.24, `${'$'}{label} clipped dynamic obstacle at (${'$'}{o.x.toFixed(1)},${'$'}{o.z.toFixed(1)}): d=${'$'}{d.toFixed(2)}`);
                      }
                    }
                    const pairDist = Math.hypot(hero.nav.x - fox.nav.x, hero.nav.z - fox.nav.z);
                    if (pairDist < minHeroFoxDist) minHeroFoxDist = pairDist;
                    assert.ok(pairDist >= 0.88, `Hero & Fox overlapped: d=${'$'}{pairDist.toFixed(2)} at frame ${'$'}{frame} (habits=${'$'}{habitCount})`);
                  }

                  assert.ok(hero.maxWalkSec <= 7.8, `Hero walked continuously for ${'$'}{hero.maxWalkSec}s (possible loop)`);
                  assert.ok(fox.maxWalkSec <= 7.8, `Fox walked continuously for ${'$'}{fox.maxWalkSec}s (possible loop)`);
                  assert.ok(hero.visited.size >= 4, `Hero visited too few nodes: ${'$'}{hero.visited.size}`);
                  assert.ok(fox.visited.size >= 4, `Fox visited too few nodes: ${'$'}{fox.visited.size}`);
                  console.log(`NAV_SIM_OK habits=${'$'}{habitCount} minSep=${'$'}{minHeroFoxDist.toFixed(2)} socials=${'$'}{socialCount} heroNodes=${'$'}{hero.visited.size} foxNodes=${'$'}{fox.visited.size}`);
                }
            """.trimIndent(),
        )
        assertTrue(output.contains("NAV_SIM_OK habits=0"))
        assertTrue(output.contains("NAV_SIM_OK habits=3"))
        assertTrue(output.contains("NAV_SIM_OK habits=8"))
    }
}
