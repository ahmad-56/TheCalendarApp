function openMap(latitude, longitude, zoom, dark, label) {
  const surface = document.getElementById('map');
  surface.classList.toggle('dark', dark);
  surface.setAttribute('aria-label', label);
  const map = L.map(surface, {
    minZoom: 2,
    maxZoom: 19,
    maxBounds: [[-85.05112878, -180], [85.05112878, 180]],
    maxBoundsViscosity: 1
  }).setView([latitude, longitude], zoom);
  map.attributionControl.setPrefix(false);

  const tiles = L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    noWrap: true,
    attribution: '<a href="https://www.openstreetmap.org/copyright">© OpenStreetMap contributors</a>'
  });
  let hasTiles = false;
  tiles.on('tileload', () => { hasTiles = true; });
  tiles.on('load', () => JournalMap.tilesAvailable(hasTiles));
  tiles.addTo(map);

  function publishCenter() {
    const point = map.getCenter().wrap();
    JournalMap.move(point.lat, point.lng, map.getZoom());
  }

  map.on('moveend', publishCenter);
  map.on('click', event => map.panTo(event.latlng, { animate: false }));
  publishCenter();
}
