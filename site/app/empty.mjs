// mediabunny imports node:fs/promises for its Node reader, which a browser never uses. The import map
// sends that import here, a real file, so the page needs no data: URL in its script-src.
export default {}
