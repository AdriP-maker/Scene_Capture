import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createAjv, validatePath, validateSingleObject } from "../validate.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const dataDir = path.resolve(__dirname, "../../data");
const validDir = path.resolve(__dirname, "fixtures/valid");
const invalidDir = path.resolve(__dirname, "fixtures/invalid");

// 1. Catálogo real completo
const catalogResult = validatePath(dataDir);
assert.equal(catalogResult.errors.length, 0, `catalog/data debe pasar sin errores: ${catalogResult.errors.join("\n")}`);
assert.ok(catalogResult.count >= 33, `Se esperaban >= 33 archivos semilla, encontrados ${catalogResult.count}`);
console.log(`PASS: catalog/data (${catalogResult.count} archivos, 0 errores)`);

// 2. Fixtures válidos
const ajv = createAjv();
for (const file of fs.readdirSync(validDir).filter((f) => f.endsWith(".json")).sort()) {
  const doc = JSON.parse(fs.readFileSync(path.join(validDir, file), "utf8"));
  const errs = validateSingleObject(doc, ajv, { label: file });
  assert.equal(errs.length, 0, `Fixture válido '${file}' falló: ${errs.join("\n")}`);
  console.log(`PASS (valid fixture): ${file}`);
}

// 3. Fixtures inválidos (todos deben fallar con el error esperado)
const expectedInvalid = {
  "bad-id-path.json": "no coincide con la ruta",
  "missing-mount-ref.json": "montura inexistente",
  "focal-min-gt-max.json": "focalLengthMm.min",
  "sensor-diagonal-mismatch.json": "diagonal del sensor",
  "missing-sources.json": "sources",
  "prime-with-range.json": "prime",
};

for (const [file, expectedSubstring] of Object.entries(expectedInvalid)) {
  const fullPath = path.join(invalidDir, file);
  assert.ok(fs.existsSync(fullPath), `Falta fixture inválido: ${file}`);
  let errs;
  if (file === "bad-id-path.json") {
    const doc = JSON.parse(fs.readFileSync(fullPath, "utf8"));
    errs = validateSingleObject(doc, ajv, { label: file, expectedId: "canon.expected-slug" });
  } else if (file === "missing-mount-ref.json") {
    const tmpDir = path.join(__dirname, ".tmp-ref-test");
    fs.rmSync(tmpDir, { recursive: true, force: true });
    fs.mkdirSync(path.join(tmpDir, "cameras/canon"), { recursive: true });
    fs.copyFileSync(fullPath, path.join(tmpDir, "cameras/canon/bad-mount.json"));
    errs = validatePath(tmpDir).errors;
    fs.rmSync(tmpDir, { recursive: true, force: true });
  } else {
    const doc = JSON.parse(fs.readFileSync(fullPath, "utf8"));
    errs = validateSingleObject(doc, ajv, { label: file });
  }
  assert.ok(errs.length > 0, `Fixture inválido '${file}' debió fallar`);
  assert.ok(
    errs.some((e) => e.toLowerCase().includes(expectedSubstring.toLowerCase())),
    `Fixture '${file}' falló, pero sin '${expectedSubstring}': ${errs.join(" | ")}`
  );
  console.log(`PASS (rejected invalid): ${file} -> ${errs[0]}`);
}

console.log("ALL CATALOG TESTS PASSED");
