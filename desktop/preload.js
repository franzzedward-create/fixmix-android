const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('FixMixNative', {
  nextName: (ext) => ipcRenderer.sendSync('fm-nextName', ext),
  begin: (name, mime) => ipcRenderer.sendSync('fm-begin', name, mime),
  append: (b64) => ipcRenderer.sendSync('fm-append', b64),
  finish: () => ipcRenderer.sendSync('fm-finish'),
  openFolder: () => ipcRenderer.send('fm-openFolder'),
  desktop: true
});
