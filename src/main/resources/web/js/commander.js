let orderMap = null;
let pickMode = 'depart';
let departCoords = { lat: 5.3572, lng: -3.9522 };
let arriveeCoords = { lat: 5.3235, lng: -4.0218 };
let departMarker = null;
let arriveeMarker = null;
let routeLine = null;

document.addEventListener('DOMContentLoaded', () => {
  const dateInput = document.getElementById('ordDate');
  const today = new Date().toISOString().split('T')[0];
  const tomorrow = new Date(Date.now() + 86400000).toISOString().split('T')[0];
  dateInput.min = today;
  dateInput.value = tomorrow;

  if (!getClientToken()) {
    document.getElementById('guestBanner').classList.remove('hidden');
  }
  initOrderMap();
});

function initOrderMap() {
  if (typeof L === 'undefined') return;
  orderMap = L.map('orderMap').setView([5.345, -3.985], 12);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    attribution: '&copy; OpenStreetMap'
  }).addTo(orderMap);

  orderMap.on('click', (e) => {
    if (pickMode === 'depart') {
      departCoords = { lat: e.latlng.lat, lng: e.latlng.lng };
      showToast('Point de départ placé !');
    } else {
      arriveeCoords = { lat: e.latlng.lat, lng: e.latlng.lng };
      showToast('Point d\'arrivée placé !');
    }
    refreshOrderMarkers();
  });
  refreshOrderMarkers();
}

function setMapPickMode(mode) {
  pickMode = mode;
  showToast(mode === 'depart' ? 'Cliquez sur la carte pour placer le DÉPART' : 'Cliquez sur la carte pour placer l\'ARRIVÉE');
}

function useMyGps() {
  if (!navigator.geolocation) {
    showToast('Géolocalisation non supportée.', 'error');
    return;
  }
  navigator.geolocation.getCurrentPosition(pos => {
    if (pickMode === 'depart') {
      departCoords = { lat: pos.coords.latitude, lng: pos.coords.longitude };
    } else {
      arriveeCoords = { lat: pos.coords.latitude, lng: pos.coords.longitude };
    }
    orderMap.setView([pos.coords.latitude, pos.coords.longitude], 14);
    refreshOrderMarkers();
    showToast('Position GPS capturée !');
  }, () => showToast('Impossible de récupérer votre position GPS.', 'error'));
}

function refreshOrderMarkers() {
  if (!orderMap) return;
  if (departMarker) orderMap.removeLayer(departMarker);
  if (arriveeMarker) orderMap.removeLayer(arriveeMarker);
  if (routeLine) orderMap.removeLayer(routeLine);

  departMarker = L.circleMarker([departCoords.lat, departCoords.lng], {
    radius: 9, color: '#17524E', fillColor: '#10B981', fillOpacity: 1
  }).addTo(orderMap).bindPopup('Départ');

  arriveeMarker = L.circleMarker([arriveeCoords.lat, arriveeCoords.lng], {
    radius: 9, color: '#B87B42', fillColor: '#D2955A', fillOpacity: 1
  }).addTo(orderMap).bindPopup('Arrivée');

  routeLine = L.polyline([[departCoords.lat, departCoords.lng], [arriveeCoords.lat, arriveeCoords.lng]], {
    color: '#17524E', weight: 3, dashArray: '6 6'
  }).addTo(orderMap);

  const km = haversineKm(departCoords.lat, departCoords.lng, arriveeCoords.lat, arriveeCoords.lng);
  document.getElementById('distancePreview').textContent = `Distance estimée : ${km} km`;
}

async function submitOrder(e) {
  e.preventDefault();
  if (!getClientToken()) {
    showToast('Veuillez d\'abord vous connecter ou créer un compte.', 'error');
    setTimeout(() => { window.location.href = 'espace-client.html?next=commander.html'; }, 900);
    return;
  }
  try {
    const data = await clientApiFetch('/client/demandes', {
      method: 'POST',
      body: JSON.stringify({
        adresseDepart: document.getElementById('ordDepart').value,
        repereDepart: document.getElementById('ordRepereDepart').value,
        adresseArrivee: document.getElementById('ordArrivee').value,
        repereArrivee: document.getElementById('ordRepereArrivee').value,
        latDepart: departCoords.lat,
        lngDepart: departCoords.lng,
        latArrivee: arriveeCoords.lat,
        lngArrivee: arriveeCoords.lng,
        dateSouhaitee: document.getElementById('ordDate').value,
        typeLogement: document.getElementById('ordTypeLogement').value,
        volumeEstimatif: document.getElementById('ordVolume').value,
        servicesComplementaires: document.getElementById('ordServices').value,
        descriptionBiens: document.getElementById('ordBiens').value,
        observations: document.getElementById('ordObs').value
      })
    });
    showToast(data.message);
    setTimeout(() => { window.location.href = 'espace-client.html'; }, 1000);
  } catch (err) {
    showToast(err.message, 'error');
  }
}
