// Fix&Mix desktop: the same editor as the web and phone app, running locally with every AI model bundled.
const { app, BrowserWindow, ipcMain, shell, Menu } = require('electron');
const path = require('path');
const fs = require('fs');

app.setAppUserModelId('com.fixmix.desktop');
const saveDir = () => path.join(app.getPath('pictures'), 'Fix&Mix');
let out = null, outPath = null;

function nextName(ext) {
  let max = 0;
  try {
    fs.mkdirSync(saveDir(), { recursive: true });
    for (const n of fs.readdirSync(saveDir())) {
      const m = /^FM_Image_(\d+)\.[A-Za-z]+$/.exec(n);
      if (m) max = Math.max(max, parseInt(m[1], 10));
    }
  } catch (e) {}
  return 'FM_Image_' + String(max + 1).padStart(2, '0') + '.' + ext;
}

// synchronous bridge with the same shape as the phone app's, so the editor saves straight into Pictures\Fix&Mix
ipcMain.on('fm-nextName', (e, ext) => { e.returnValue = nextName(ext || 'jpg'); });
ipcMain.on('fm-begin', (e, name) => {
  try {
    if (out) { try { fs.closeSync(out); } catch (_) {} }
    fs.mkdirSync(saveDir(), { recursive: true });
    let n = path.basename(String(name || 'FM_Image.jpg'));
    let p = path.join(saveDir(), n);
    if (fs.existsSync(p)) { const ext = path.extname(n).slice(1) || 'jpg'; n = nextName(ext); p = path.join(saveDir(), n); }
    out = fs.openSync(p, 'w'); outPath = p; e.returnValue = true;
  } catch (err) { out = null; e.returnValue = false; }
});
ipcMain.on('fm-append', (e, b64) => {
  try { if (!out) throw 0; fs.writeSync(out, Buffer.from(b64, 'base64')); e.returnValue = true; }
  catch (err) { e.returnValue = false; }
});
ipcMain.on('fm-finish', (e) => {
  try { if (!out) throw 0; fs.closeSync(out); out = null; e.returnValue = true; }
  catch (err) { out = null; e.returnValue = false; }
});
ipcMain.on('fm-openFolder', () => { shell.openPath(saveDir()); });

function createWindow() {
  Menu.setApplicationMenu(null);
  const win = new BrowserWindow({
    width: 1400, height: 900, minWidth: 900, minHeight: 600,
    backgroundColor: '#1f2023', title: 'Fix&Mix', show: false,
    icon: path.join(__dirname, 'app', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, spellcheck: false }
  });
  win.once('ready-to-show', () => { win.maximize(); win.show(); });
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https?:/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('page-title-updated', (e) => { e.preventDefault(); win.setTitle('Fix&Mix'); });
  // F11 full screen, Ctrl+Shift+I developer tools for troubleshooting
  win.webContents.on('before-input-event', (e, input) => {
    if (input.type !== 'keyDown') return;
    if (input.key === 'F11') { win.setFullScreen(!win.isFullScreen()); e.preventDefault(); }
    if (input.control && input.shift && input.key.toLowerCase() === 'i') { win.webContents.toggleDevTools(); e.preventDefault(); }
  });
  win.loadFile(path.join(__dirname, 'app', 'index.html'));
}

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { const w = BrowserWindow.getAllWindows()[0]; if (w) { if (w.isMinimized()) w.restore(); w.focus(); } });
  app.whenReady().then(createWindow);
  app.on('window-all-closed', () => app.quit());
}
