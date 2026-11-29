// Stands in for node:fs/promises. mediabunny imports that module for its Node reader, which a
// browser never uses. The import map points the import at this real file, so the page needs no
// data: URL in its script-src.
export default {}
