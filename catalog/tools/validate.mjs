import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import Ajv2020 from "ajv/dist/2020.js";
import addFormats from "ajv-formats";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const DEFAULT_SCHEMA_DIR = path.resolve(__dirname, "../schema/v1");

const KIND_TO_SCHEMA = {
  mount: "https://scenecapture.io/schema/v1/mount.schema.json",
  camera: "https://scenecapture.io/schema/v1/camera.schema.json",
  lens: "https://scenecapture.io/schema/v1/lens.schema.json",
  adapter: "https://scenecapture.io/schema/v1/adapter.schema.json",
  "phone-calibration": "https://scenecapture.io/schema/v1/phone-calibration.schema.json",
  "camera-exposure-profile": "https://scenecapture.io/schema/v1/camera-exposure-profile.schema.json",
  "user-bundle": "https://scenecapture.io/schema/v1/user-bundle.schema.json",
};

const SENSOR_DIAGONAL_RANGES_MM = {
  "1in": [15.0, 16.8],
  mft: [20.8, 22.5],
  "aps-c": [26.0, 29.5],
  "aps-h": [32.5, 35.5],
  "full-frame": [42.5, 44.0],
  "medium-44x33": [53.5, 56.0],
  "medium-54x40": [65.5, 68.5],
  other: [4.0, 150.0],
};

export function createAjv(schemaDir = DEFAULT_SCHEMA_DIR) {
  const ajv = new Ajv2020({ allErrors: true, strict: false });
  addFormats(ajv);
  for (const file of fs.readdirSync(schemaDir).filter((f) => f.endsWith(".schema.json")).sort()) {
    const schema = JSON.parse(fs.readFileSync(path.join(schemaDir, file), "utf8"));
    ajv.addSchema(schema);
  }
  return ajv;
}

function walkJsonFiles(dir) {
  const results = [];
  if (!fs.existsSync(dir)) return results;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) results.push(...walkJsonFiles(full));
    else if (entry.isFile() && entry.name.endsWith(".json")) results.push(full);
  }
  return results.sort();
}

function expectedIdFromRelativePath(relPosix) {
  // mounts/<brand>/<slug>.json -> <brand>.<slug>
  // calibration/phones/<brand>/<slug>.json -> <brand>.<slug>
  const parts = relPosix.split("/");
  if (parts.length < 3) return null;
  const brand = parts[parts.length - 2];
  const slug = parts[parts.length - 1].replace(/\.json$/, "");
  return `${brand}.${slug}`;
}

export function validateSingleObject(doc, ajv, { label = "<inline>", requireHttpsSource = true, expectedId = null } = {}) {
  const errors = [];
  if (!doc || typeof doc !== "object" || Array.isArray(doc)) {
    return [`${label}: el documento debe ser un objeto JSON`];
  }
  const schemaId = KIND_TO_SCHEMA[doc.kind];
  if (!schemaId) {
    return [`${label}: campo 'kind' desconocido o ausente (${String(doc.kind)})`];
  }
  const validate = ajv.getSchema(schemaId);
  if (!validate) {
    return [`${label}: no se encontró el esquema ${schemaId}`];
  }
  if (!validate(doc)) {
    for (const err of validate.errors ?? []) {
      errors.push(`${label} [schema]: ${err.instancePath || "/"} ${err.message}`);
    }
    return errors;
  }

  // Coherencia id <-> ruta
  if (expectedId && doc.id !== expectedId) {
    errors.push(`${label} [semantic]: id '${doc.id}' no coincide con la ruta esperada '${expectedId}'`);
  }

  // Fuentes https obligatorias en catálogo comunitario
  if (requireHttpsSource && doc.kind !== "user-bundle") {
    const sources = doc.meta?.sources ?? [];
    const hasHttps = sources.some((s) => typeof s.url === "string" && s.url.startsWith("https://"));
    if (!hasHttps) {
      errors.push(`${label} [semantic]: meta.sources debe incluir al menos una URL https://`);
    }
  }

  // Coherencia diagonal del sensor vs format
  if (doc.kind === "camera") {
    const { format, widthMm, heightMm } = doc.sensor;
    const diag = Math.hypot(widthMm, heightMm);
    const range = SENSOR_DIAGONAL_RANGES_MM[format];
    if (range && (diag < range[0] || diag > range[1])) {
      errors.push(
        `${label} [semantic]: diagonal del sensor (${diag.toFixed(2)} mm) fuera de rango para '${format}' [${range[0]}, ${range[1]}]`
      );
    }
    if (doc.iso && doc.iso.nativeMin > doc.iso.nativeMax) {
      errors.push(`${label} [semantic]: iso.nativeMin (${doc.iso.nativeMin}) > iso.nativeMax (${doc.iso.nativeMax})`);
    }
  }

  // Coherencia focal y apertura variable en lentes
  if (doc.kind === "lens") {
    const { min, max } = doc.focalLengthMm;
    if (min > max) {
      errors.push(`${label} [semantic]: focalLengthMm.min (${min}) > max (${max})`);
    }
    if (doc.type === "prime" && min !== max) {
      errors.push(`${label} [semantic]: un lente 'prime' debe tener focalLengthMm.min === max (${min} != ${max})`);
    }
    if (doc.type === "zoom" && min >= max) {
      errors.push(`${label} [semantic]: un lente 'zoom' debe tener focalLengthMm.min < max (${min} >= ${max})`);
    }
    if (Array.isArray(doc.maxAperture)) {
      for (let i = 1; i < doc.maxAperture.length; i++) {
        if (doc.maxAperture[i].focalMm <= doc.maxAperture[i - 1].focalMm) {
          errors.push(`${label} [semantic]: maxAperture debe estar ordenado por focalMm estrictamente ascendente`);
          break;
        }
      }
      const first = doc.maxAperture[0].focalMm;
      const last = doc.maxAperture[doc.maxAperture.length - 1].focalMm;
      if (first !== min || last !== max) {
        errors.push(
          `${label} [semantic]: maxAperture debe cubrir los extremos [${min}, ${max}] (recibido [${first}, ${last}])`
        );
      }
    }
    if (doc.minAperture != null) {
      const widest = Array.isArray(doc.maxAperture)
        ? Math.min(...doc.maxAperture.map((p) => p.fNumber))
        : doc.maxAperture;
      if (doc.minAperture < widest) {
        errors.push(`${label} [semantic]: minAperture (f/${doc.minAperture}) más luminosa que maxAperture (f/${widest})`);
      }
    }
  }

  return errors;
}

export function validatePath(targetPath, { schemaDir = DEFAULT_SCHEMA_DIR, checkReferences = true, checkPathId = true } = {}) {
  const ajv = createAjv(schemaDir);
  const absTarget = path.resolve(targetPath);
  const stat = fs.statSync(absTarget);

  if (stat.isFile()) {
    const doc = JSON.parse(fs.readFileSync(absTarget, "utf8"));
    const errors = validateSingleObject(doc, ajv, { label: absTarget });
    return { count: 1, errors };
  }

  const files = walkJsonFiles(absTarget);
  const docs = [];
  const errors = [];
  const seenIds = new Map();
  const mountIds = new Set();
  const cameraIds = new Set();

  for (const file of files) {
    const relPosix = path.relative(absTarget, file).split(path.sep).join("/");
    let doc;
    try {
      doc = JSON.parse(fs.readFileSync(file, "utf8"));
    } catch (e) {
      errors.push(`${relPosix} [json]: ${e.message}`);
      continue;
    }

    const expectedId = checkPathId ? expectedIdFromRelativePath(relPosix) : null;
    const fileErrors = validateSingleObject(doc, ajv, { label: relPosix, expectedId });
    errors.push(...fileErrors);

    if (doc.id) {
      if (seenIds.has(doc.id)) {
        errors.push(`${relPosix} [semantic]: id duplicado '${doc.id}' (ya definido en ${seenIds.get(doc.id)})`);
      } else {
        seenIds.set(doc.id, relPosix);
      }
    }
    if (doc.kind === "mount" && doc.id) mountIds.add(doc.id);
    if (doc.kind === "camera" && doc.id) cameraIds.add(doc.id);
    docs.push({ relPosix, doc });
  }

  if (checkReferences) {
    for (const { relPosix, doc } of docs) {
      if (doc.kind === "camera" && doc.mount && !mountIds.has(doc.mount)) {
        errors.push(`${relPosix} [ref]: montura inexistente '${doc.mount}'`);
      }
      if (doc.kind === "lens" && Array.isArray(doc.mounts)) {
        for (const m of doc.mounts) {
          if (!mountIds.has(m)) {
            errors.push(`${relPosix} [ref]: montura inexistente '${m}'`);
          }
        }
      }
      if (doc.kind === "adapter") {
        if (doc.lensMount && !mountIds.has(doc.lensMount)) {
          errors.push(`${relPosix} [ref]: lensMount inexistente '${doc.lensMount}'`);
        }
        if (doc.bodyMount && !mountIds.has(doc.bodyMount)) {
          errors.push(`${relPosix} [ref]: bodyMount inexistente '${doc.bodyMount}'`);
        }
      }
      if (doc.kind === "camera-exposure-profile" && doc.cameraId && !cameraIds.has(doc.cameraId)) {
        errors.push(`${relPosix} [ref]: cameraId inexistente '${doc.cameraId}'`);
      }
    }
  }

  return { count: files.length, errors };
}

// CLI entrypoint
if (process.argv[1] && path.resolve(process.argv[1]) === __filename) {
  const target = process.argv[2] ?? path.resolve(__dirname, "../data");
  const { count, errors } = validatePath(target);
  if (errors.length > 0) {
    console.error(`ERROR: ${count} archivos revisados, ${errors.length} error(es):`);
    for (const err of errors) console.error("  -", err);
    process.exit(1);
  }
  console.log(`OK: ${count} archivos, 0 errores`);
}
