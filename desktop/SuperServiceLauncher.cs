using System;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Threading;

namespace SuperServiceLauncher
{
    internal static class Program
    {
        private const int PreferredPort = 4173;

        [STAThread]
        private static int Main()
        {
            string baseDir = AppDomain.CurrentDomain.BaseDirectory;
            string webRoot = ResolveWebRoot(baseDir);
            if (string.IsNullOrEmpty(webRoot))
            {
                return 1;
            }

            int port = FindAvailablePort(PreferredPort);
            string url = string.Format("http://127.0.0.1:{0}/", port);

            using (var listener = new HttpListener())
            {
                listener.Prefixes.Add(url);
                listener.Start();

                var serverThread = new Thread(() => ServeLoop(listener, webRoot))
                {
                    IsBackground = true
                };
                serverThread.Start();

                string browserPath = FindDesktopBrowser();
                Process proc = null;
                if (!string.IsNullOrEmpty(browserPath))
                {
                    var psi = new ProcessStartInfo
                    {
                        FileName = browserPath,
                        Arguments = "--app=" + url + " --new-window",
                        UseShellExecute = false
                    };
                    proc = Process.Start(psi);
                }
                else
                {
                    Process.Start(new ProcessStartInfo { FileName = url, UseShellExecute = true });
                }

                if (proc != null)
                {
                    proc.WaitForExit();
                }
                else
                {
                    Thread.Sleep(30000);
                }
            }
            return 0;
        }

        private static string ResolveWebRoot(string baseDir)
        {
            string direct = Path.GetFullPath(Path.Combine(baseDir, "web"));
            if (File.Exists(Path.Combine(direct, "index.html"))) return direct;

            string sibling = Path.GetFullPath(Path.Combine(baseDir, "..", "web"));
            if (File.Exists(Path.Combine(sibling, "index.html"))) return sibling;

            return null;
        }

        private static int FindAvailablePort(int preferred)
        {
            try
            {
                var probe = new TcpListener(IPAddress.Loopback, preferred);
                probe.Start();
                probe.Stop();
                return preferred;
            }
            catch
            {
                var fallback = new TcpListener(IPAddress.Loopback, 0);
                fallback.Start();
                int port = ((IPEndPoint)fallback.LocalEndpoint).Port;
                fallback.Stop();
                return port;
            }
        }

        private static void ServeLoop(HttpListener listener, string webRoot)
        {
            string normalizedRoot = Path.GetFullPath(webRoot);
            while (listener.IsListening)
            {
                HttpListenerContext ctx;
                try
                {
                    ctx = listener.GetContext();
                }
                catch
                {
                    break;
                }

                ThreadPool.QueueUserWorkItem(_ => HandleRequest(ctx, normalizedRoot));
            }
        }

        private static void HandleRequest(HttpListenerContext ctx, string webRoot)
        {
            try
            {
                string rawPath = Uri.UnescapeDataString(ctx.Request.Url.AbsolutePath ?? "/");
                if (rawPath == "/") rawPath = "/index.html";
                string rel = rawPath.TrimStart('/').Replace('/', Path.DirectorySeparatorChar);
                string candidate = Path.GetFullPath(Path.Combine(webRoot, rel));

                if (!candidate.StartsWith(webRoot, StringComparison.OrdinalIgnoreCase))
                {
                    ctx.Response.StatusCode = 403;
                    ctx.Response.Close();
                    return;
                }

                if (!File.Exists(candidate))
                {
                    candidate = Path.Combine(webRoot, "index.html");
                }

                byte[] bytes = File.ReadAllBytes(candidate);
                ctx.Response.ContentType = GetMimeType(Path.GetExtension(candidate));
                ctx.Response.ContentLength64 = bytes.Length;
                ctx.Response.OutputStream.Write(bytes, 0, bytes.Length);
            }
            catch
            {
                try { ctx.Response.StatusCode = 500; } catch { }
            }
            finally
            {
                try { ctx.Response.Close(); } catch { }
            }
        }

        private static string GetMimeType(string ext)
        {
            switch ((ext ?? "").ToLowerInvariant())
            {
                case ".html": return "text/html; charset=utf-8";
                case ".js":
                case ".mjs": return "application/javascript; charset=utf-8";
                case ".css": return "text/css; charset=utf-8";
                case ".json": return "application/json; charset=utf-8";
                case ".webmanifest": return "application/manifest+json; charset=utf-8";
                case ".png": return "image/png";
                case ".jpg":
                case ".jpeg": return "image/jpeg";
                case ".svg": return "image/svg+xml";
                case ".ico": return "image/x-icon";
                default: return "application/octet-stream";
            }
        }

        private static string FindDesktopBrowser()
        {
            string[] candidates =
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Microsoft", "Edge", "Application", "msedge.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Microsoft", "Edge", "Application", "msedge.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "Google", "Chrome", "Application", "chrome.exe"),
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86), "Google", "Chrome", "Application", "chrome.exe"),
            };

            foreach (string path in candidates)
            {
                if (!string.IsNullOrEmpty(path) && File.Exists(path)) return path;
            }
            return null;
        }
    }
}
