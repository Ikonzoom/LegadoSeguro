// Revisión del rostro con visión por computador (MediaPipe Face Detector, el mismo modelo de LegadoSeguro JS).
// Corre en el navegador: la imagen NO sale del equipo para esta revisión. Es una ayuda para encuadrar la selfie,
// no reemplaza una verificación facial real. Si el modelo no carga, la foto NO se acepta sin revisar.
const VERSION = '1.2.3';
const LIBRERIA = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/vision_bundle.mjs`;
const WASM = `https://cdn.jsdelivr.net/npm/@mediapipe/tasks-vision@${VERSION}/wasm`;
const MODELO = 'https://storage.googleapis.com/mediapipe-models/face_detector/blaze_face_short_range/float16/1/blaze_face_short_range.tflite';
const ESPERA_MS = 30000;

let detector = null;

function cargar() {
  detector ??= import(LIBRERIA).then(async ({ FaceDetector, FilesetResolver }) => {
    const archivos = await FilesetResolver.forVisionTasks(WASM);
    return FaceDetector.createFromOptions(archivos, {
      baseOptions: { modelAssetPath: MODELO },
      runningMode: 'IMAGE',
      minDetectionConfidence: 0.6
    });
  });
  return detector;
}

/** Devuelve null si la foto sirve, o un mensaje que explica qué corregir. */
export async function revisar(foto) {
  let d;
  try {
    d = await Promise.race([cargar(), new Promise((_, falla) => setTimeout(() => falla(new Error('tiempo')), ESPERA_MS))]);
  } catch {
    detector = null;
    return 'No se pudo cargar la revisión de tu rostro. Revisa tu conexión; si usas un bloqueador de anuncios o la ' +
      'protección estricta contra rastreo, desactívalos para este sitio. Luego vuelve a tomar la foto.';
  }
  const rostros = d.detect(foto).detections;
  if (rostros.length === 0) return 'No se detecta ningún rostro. Toma una selfie donde se vea tu cara de frente.';
  if (rostros.length > 1) return 'Se detecta más de un rostro. En la foto debes salir solo tú.';
  const caja = rostros[0].boundingBox;
  if (!caja) return 'No se pudo medir tu rostro. Intenta con otra foto.';
  const ancho = caja.width / foto.width;
  if (ancho < 0.25) return 'Tu rostro se ve muy pequeño. Acércate a la cámara.';
  if (ancho > 0.85) return 'Tu rostro ocupa demasiado espacio. Aléjate un poco para que se vea completo.';
  const cx = (caja.originX + caja.width / 2) / foto.width;
  const cy = (caja.originY + caja.height / 2) / foto.height;
  if (cx < 0.25 || cx > 0.75 || cy < 0.15 || cy > 0.85) return 'Centra tu rostro en la foto.';
  return null;
}
