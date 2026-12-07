const { contextBridge } = require("electron");

contextBridge.exposeInMainWorld("superServiceDesktop", {
  isDesktopApp: true,
  platform: process.platform,
});
