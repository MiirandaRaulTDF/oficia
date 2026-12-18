const http = require("http");
const fs = require("fs");
const path = require("path");

const HOST = "127.0.0.1";
const PORT = Number(process.env.FRONTEND_PORT || 5500);
const ROOT = path.resolve(__dirname);
const TYPES = {
  ".css": "text/css; charset=utf-8",
  ".html": "text/html; charset=utf-8",
  ".ico": "image/x-icon",
  ".js": "text/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".webp": "image/webp",
  ".svg": "image/svg+xml",
  ".woff2": "font/woff2",
  ".woff": "font/woff",
  ".txt": "text/plain; charset=utf-8",
};

/** Servidor estático local: publica sólo la carpeta static/ y nunca escucha fuera de la PC. */
const server = http.createServer((request, response) => {
  let pathname;
  try {
    pathname = decodeURIComponent(new URL(request.url, `http://${HOST}:${PORT}`).pathname);
  } catch {
    response.writeHead(400).end("La dirección solicitada no es válida.");
    return;
  }

  const requestedPath = pathname === "/" ? "/index.html" : pathname;
  const filePath = path.resolve(ROOT, `.${requestedPath}`);
  if (filePath !== ROOT && !filePath.startsWith(`${ROOT}${path.sep}`)) {
    response.writeHead(403).end("Acceso denegado.");
    return;
  }
  const relativePath = path.relative(ROOT, filePath).split(path.sep).join("/");
  if (relativePath === "index-mejorado.html"
      || relativePath.startsWith("backup/")
      || relativePath.startsWith("backup_v2_pre_rediseno/")) {
    response.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" })
      .end("El archivo no forma parte de la versión vigente de OficIA.");
    return;
  }

  fs.stat(filePath, (statError, stat) => {
    if (statError || !stat.isFile()) {
      // Si quien pide es un navegador, mostramos la página 404 de OficIA; el resto recibe texto plano.
      const quiereHtml = String(request.headers.accept || "").includes("text/html");
      const paginaError = path.join(ROOT, "error", "404.html");
      if (quiereHtml && fs.existsSync(paginaError)) {
        response.writeHead(404, { "Content-Type": TYPES[".html"], "Cache-Control": "no-store" });
        fs.createReadStream(paginaError).pipe(response);
        return;
      }
      response.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" })
        .end("No se encontró el archivo solicitado.");
      return;
    }
    response.writeHead(200, {
      "Content-Type": TYPES[path.extname(filePath).toLowerCase()] || "application/octet-stream",
      "X-Content-Type-Options": "nosniff",
      "Cache-Control": "no-store",
    });
    fs.createReadStream(filePath).pipe(response);
  });
});

server.listen(PORT, HOST, () => {
  console.log(`OficIA Frontend disponible en http://${HOST}:${PORT}`);
  console.log("Para apagarlo, cerrá esta ventana o presioná Ctrl+C.");
});
