const { app, BrowserWindow, Menu, session, shell } = require("electron");
const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");

const PREFERRED_PORT = 4173;
const HOST = "127.0.0.1";

const MIME_TYPES = {
  ".html": "text/html; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".mjs": "application/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".webmanifest": "application/manifest+json; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".svg": "image/svg+xml",
  ".ico": "image/x-icon",
};

function resolveWebRoot() {
  const bundled = path.join(__dirname, "web");
  if (fs.existsSync(path.join(bundled, "index.html"))) {
    return bundled;
  }
  return path.resolve(__dirname, "..", "web");
}

function startStaticServer(webRoot) {
  const server = http.createServer((req, res) => {
    try {
      const reqUrl = new URL(req.url || "/", `http://${HOST}`);
      let relPath = decodeURIComponent(reqUrl.pathname);
      if (relPath === "/") relPath = "/index.html";

      const resolvedPath = path.normalize(path.join(webRoot, relPath));
      if (!resolvedPath.startsWith(webRoot)) {
        res.writeHead(403, { "Content-Type": "text/plain; charset=utf-8" });
        res.end("Forbidden");
        return;
      }

      fs.readFile(resolvedPath, (err, content) => {
        if (err) {
          if (err.code === "ENOENT") {
            fs.readFile(path.join(webRoot, "index.html"), (fallbackErr, html) => {
              if (fallbackErr) {
                res.writeHead(404, { "Content-Type": "text/plain; charset=utf-8" });
                res.end("Not Found");
                return;
              }
              res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
              res.end(html);
            });
            return;
          }
          res.writeHead(500, { "Content-Type": "text/plain; charset=utf-8" });
          res.end("Internal Server Error");
          return;
        }

        const ext = path.extname(resolvedPath).toLowerCase();
        res.writeHead(200, {
          "Content-Type": MIME_TYPES[ext] || "application/octet-stream",
          "Cache-Control": ext === ".html" || ext === ".js" ? "no-cache" : "public, max-age=3600",
        });
        res.end(content);
      });
    } catch {
      res.writeHead(400, { "Content-Type": "text/plain; charset=utf-8" });
      res.end("Bad Request");
    }
  });

  return new Promise((resolve, reject) => {
    server.once("error", (err) => {
      if (err && err.code === "EADDRINUSE") {
        server.listen(0, HOST, () => {
          const addr = server.address();
          resolve({ server, port: addr.port });
        });
      } else {
        reject(err);
      }
    });
    server.listen(PREFERRED_PORT, HOST, () => {
      const addr = server.address();
      resolve({ server, port: addr.port });
    });
  });
}

function isAllowedAuthPopupUrl(urlStr) {
  try {
    const parsed = new URL(urlStr);
    if (parsed.hostname === "127.0.0.1" || parsed.hostname === "localhost") {
      return true;
    }
    return (
      parsed.protocol === "https:" &&
      (parsed.hostname === "accounts.google.com" ||
        parsed.hostname.endsWith(".google.com") ||
        parsed.hostname.endsWith(".firebaseapp.com") ||
        parsed.hostname.endsWith(".web.app"))
    );
  } catch {
    return false;
  }
}

let mainWindow = null;
let localServer = null;

async function createMainWindow() {
  const webRoot = resolveWebRoot();
  const started = await startStaticServer(webRoot);
  localServer = started.server;
  const appUrl = `http://${HOST}:${started.port}`;

  session.defaultSession.setPermissionRequestHandler((webContents, permission, callback) => {
    const originUrl = webContents.getURL() || "";
    if (
      permission === "geolocation" &&
      originUrl.startsWith(`http://${HOST}:${started.port}`)
    ) {
      callback(true);
      return;
    }
    callback(permission === "clipboard-read" || permission === "clipboard-sanitized-write");
  });

  mainWindow = new BrowserWindow({
    width: 1280,
    height: 820,
    minWidth: 960,
    minHeight: 640,
    title: "Super Service — Debt & Facility Management",
    icon: path.join(__dirname, "assets", "icon.ico"),
    backgroundColor: "#F6F8FC",
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
    },
  });

  mainWindow.webContents.setWindowOpenHandler(({ url }) => {
    if (isAllowedAuthPopupUrl(url)) {
      return {
        action: "allow",
        overrideBrowserWindowOptions: {
          width: 540,
          height: 680,
          autoHideMenuBar: true,
          icon: path.join(__dirname, "assets", "icon.ico"),
          webPreferences: {
            contextIsolation: true,
            nodeIntegration: false,
          },
        },
      };
    }
    shell.openExternal(url).catch(() => {});
    return { action: "deny" };
  });

  Menu.setApplicationMenu(null);
  await mainWindow.loadURL(appUrl);
}

const gotSingleInstanceLock = app.requestSingleInstanceLock();
if (!gotSingleInstanceLock) {
  app.quit();
} else {
  app.on("second-instance", () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.focus();
    }
  });

  app.whenReady().then(() => {
    createMainWindow().catch((err) => {
      console.error("Failed to launch Super Service desktop window:", err);
      app.quit();
    });
  });

  app.on("window-all-closed", () => {
    if (localServer) {
      try {
        localServer.close();
      } catch {}
    }
    if (process.platform !== "darwin") {
      app.quit();
    }
  });
}
