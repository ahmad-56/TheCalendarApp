window.addEventListener('message', event => {
  if (window !== window.top || event.ports.length !== 1) return;
  const port = event.ports[0];
  const { latitude, longitude, zoom, dark, label } = JSON.parse(event.data);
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
  tiles.on('load', publishCenter);
  tiles.addTo(map);

  function publishCenter() {
    const point = map.getCenter().wrap();
    port.postMessage(JSON.stringify({
      latitude: point.lat, longitude: point.lng, zoom: map.getZoom(), available: hasTiles
    }));
  }

  map.on('moveend', publishCenter);
  map.on('click', event => map.panTo(event.latlng, { animate: false }));
}, { once: true });
