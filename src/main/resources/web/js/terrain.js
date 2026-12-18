let terToken = localStorage.getItem('allocamion_terrain_token') || null;
let terRole = localStorage.getItem('allocamion_terrain_role') || '';
let terDispo = true;
let simInterval = null;

document.addEventListener('DOMContentLoaded', () => {
  if (terToken) {
    showTerrainApp();
  }
});

function showToast(msg, type = 'success') {
  const t = document.getElementById('toast');
  t.textContent = msg;
  t.className = `toast show ${type}`;
  setTimeout(() => t.classList.remove('show'), 3800);
}

function quickTerrainLogin(tel) {
  document.getElementById('terTel').value = tel;
  document.getElementById('terPass').value = 'terrain2026';
  handleTerrainLogin(new Event('submit'));
}

async function handleTerrainLogin(e) {
  e.preventDefault();
  try {
    const res = await fetch(`${API}/auth/terrain/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        telephone: document.getElementById('terTel').value,
        motDePasse: document.getElementById('terPass').value
      })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Connexion échouée');
    terToken = data.token;
    terRole = data.role;
    localStorage.setItem('allocamion_terrain_token', terToken);
    localStorage.setItem('allocamion_terrain_role', terRole);
    showToast('Connecté : ' + data.profil.nom);
    showTerrainApp();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function logoutTerrain() {
  if (simInterval) clearInterval(simInterval);
  terToken = null;
  localStorage.removeItem('allocamion_terrain_token');
  localStorage.removeItem('allocamion_terrain_role');
  document.getElementById('terrainLoginView').classList.remove('hidden');
  document.getElementById('terrainAppView').classList.add('hidden');
  document.getElementById('terrainLogoutBtn').classList.add('hidden');
}

function showTerrainApp() {
  document.getElementById('terrainLoginView').classList.add('hidden');
  document.getElementById('terrainAppView').classList.remove('hidden');
  document.getElementById('terrainLogoutBtn').classList.remove('hidden');
  loadMissions();
}

async function terFetch(path, options = {}) {
  const headers = Object.assign({ 'Content-Type': 'application/json', 'Authorization': 'Bearer ' + terToken }, options.headers || {});
  const res = await fetch(API + path, Object.assign({}, options, { headers }));
  const data = await res.json();
  if (res.status === 401 || res.status === 403) {
    logoutTerrain();
    throw new Error(data.error || 'Session expirée');
  }
  if (!res.ok) throw new Error(data.error || 'Erreur serveur');
  return data;
}

async function loadMissions() {
  try {
    const data = await terFetch('/terrain/missions');
    terRole = data.role;
    terDispo = !!data.disponible;
    document.getElementById('terRoleBadge').textContent = data.role === 'TRANSPORTEUR' ? 'CHAUFFEUR / TRANSPORTEUR' : 'MANUTENTIONNAIRE';
    document.getElementById('terNom').textContent = data.nom;
    renderDispoBtn();
    renderMissions(data.missions || []);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderDispoBtn() {
  const btn = document.getElementById('btnToggleDispo');
  if (terDispo) {
    btn.className = 'btn btn-primary btn-sm';
    btn.innerHTML = '<span class="status-dot on"></span> DISPONIBLE';
  } else {
    btn.className = 'btn btn-danger btn-sm';
    btn.innerHTML = '<span class="status-dot off"></span> INDISPONIBLE';
  }
}

async function toggleDispo() {
  try {
    const data = await terFetch('/terrain/disponibilite', {
      method: 'PATCH',
      body: JSON.stringify({ disponible: !terDispo })
    });
    terDispo = !!data.disponible;
    renderDispoBtn();
    showToast('Disponibilité mise à jour dans JavaFX !');
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderMissions(missions) {
  const box = document.getElementById('missionsContainer');
  if (!missions.length) {
    box.innerHTML = '<div class="card"><p>Aucune mission affectée pour le moment.</p></div>';
    return;
  }

  box.innerHTML = missions.map(m => {
    const latD = m.geo ? m.geo.latDepart : 5.3572;
    const lngD = m.geo ? m.geo.lngDepart : -3.9522;
    const latA = m.geo ? m.geo.latArrivee : 5.3947;
    const lngA = m.geo ? m.geo.lngArrivee : -3.9874;
    const mapsDepart = `https://www.google.com/maps/dir/?api=1&destination=${latD},${lngD}`;
    const mapsArrivee = `https://www.google.com/maps/dir/?api=1&destination=${latA},${lngA}`;
    const isDriver = terRole === 'TRANSPORTEUR';

    return `
      <div class="card" style="margin-bottom:16px;">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;flex-wrap:wrap;gap:8px;">
          <div>
            <span style="font-size:0.8rem;font-weight:800;color:var(--primary);">${m.reference} · Prestation #${m.idPrestation}</span>
            <h3 style="margin:2px 0 4px;">${m.adresseDepart} → ${m.adresseArrivee}</h3>
            <div style="font-size:0.85rem;color:var(--muted);">${iconSvg('clock', 14)}${m.dateDebut} → ${m.dateFin} · ${iconSvg('truck', 14)}${m.vehicule}</div>
          </div>
          <span class="badge ${m.etat === 'TERMINEE' ? 'badge-ok' : 'badge-warn'}">${m.etat}</span>
        </div>

        <div style="margin:12px 0;padding:12px;background:#F8FAFC;border-radius:10px;font-size:0.88rem;">
          <div><strong>Client :</strong> ${m.clientNom} (${m.clientTel})
            ${m.clientTel ? `<a href="tel:${m.clientTel}" style="margin-left:8px;color:var(--primary);font-weight:700;">${iconSvg('phone', 14)}Appeler</a>` : ''}
          </div>
          <div><strong>Logement &amp; Biens :</strong> ${m.typeLogement} (${m.volumeEstimatif} m³) - ${m.descriptionBiens}</div>
          ${m.geo && m.geo.repereDepart ? `<div><strong>Repère départ :</strong> ${m.geo.repereDepart}</div>` : ''}
          ${m.geo && m.geo.repereArrivee ? `<div><strong>Repère arrivée :</strong> ${m.geo.repereArrivee}</div>` : ''}
          <div><strong>Équipe :</strong> ${(m.coequipiers || []).join(' · ')}</div>
          <div><strong>Solde restant client :</strong> <strong style="color:${m.resteAPayer > 0 ? '#B45309' : '#059669'};">${Math.round(m.resteAPayer).toLocaleString('fr-FR')} FCFA</strong></div>
        </div>

        <!-- Navigation GPS -->
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:12px;">
          <a class="btn btn-outline btn-sm" href="${mapsDepart}" target="_blank">${iconSvg('nav', 14)}GPS vers Départ</a>
          <a class="btn btn-outline btn-sm" href="${mapsArrivee}" target="_blank">${iconSvg('nav', 14)}GPS vers Arrivée</a>
        </div>

        ${isDriver && m.etat !== 'TERMINEE' ? `
          <div style="border-top:1px solid var(--border);padding-top:12px;display:flex;flex-direction:column;gap:10px;">
            <div style="display:flex;gap:8px;flex-wrap:wrap;">
              ${m.etat === 'PLANIFIEE' ? `<button class="btn btn-accent btn-sm" onclick="advanceEtat(${m.idPrestation}, 'EN_PREPARATION')">1. Je pars vers le client (Approche)</button>` : ''}
              ${(m.etat === 'PLANIFIEE' || m.etat === 'EN_PREPARATION') ? `<button class="btn btn-primary btn-sm" onclick="advanceEtat(${m.idPrestation}, 'EN_COURS')">2. Chargé - En route vers l'arrivée</button>` : ''}
              <button class="btn btn-outline btn-sm" onclick="startGpsSimulation(${m.idPrestation}, ${latD}, ${lngD}, ${latA}, ${lngA})">${iconSvg('radio', 14)}Simuler trajet GPS en direct</button>
              <button class="btn btn-outline btn-sm" onclick="sendRealGps(${m.idPrestation})">${iconSvg('pin', 14)}Envoyer ma position GPS réelle</button>
            </div>

            ${m.resteAPayer > 0 ? `
              <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;background:#FFFBEB;padding:10px;border-radius:10px;">
                <span style="font-size:0.85rem;font-weight:700;">${iconSvg('cash', 15)}Encaisser espèces :</span>
                <input class="form-control" type="number" id="cash-${m.idPrestation}" value="${Math.round(m.resteAPayer)}" style="width:140px;padding:6px 10px;" />
                <button class="btn btn-accent btn-sm" onclick="declareCash(${m.idPrestation})">Valider encaissement</button>
              </div>` : ''}

            <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;background:#ECFDF5;padding:10px;border-radius:10px;">
              <span style="font-size:0.85rem;font-weight:700;">${iconSvg('key', 15)}Clôturer (Code PIN client - démo 482910) :</span>
              <input class="form-control" id="pin-${m.idPrestation}" placeholder="Code 6 chiffres" style="width:150px;padding:6px 10px;" />
              <button class="btn btn-primary btn-sm" onclick="closeMission(${m.idPrestation})">Clôturer (TERMINEE)</button>
            </div>
          </div>
        ` : ''}
      </div>`;
  }).join('');
}

async function advanceEtat(prestId, etat) {
  try {
    const data = await terFetch(`/terrain/prestations/${prestId}/etat`, {
      method: 'PATCH',
      body: JSON.stringify({ etat })
    });
    showToast(data.message);
    loadMissions();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function closeMission(prestId) {
  const pin = document.getElementById(`pin-${prestId}`).value.trim();
  try {
    const data = await terFetch(`/terrain/prestations/${prestId}/etat`, {
      method: 'PATCH',
      body: JSON.stringify({ etat: 'TERMINEE', codeConfirmation: pin })
    });
    if (simInterval) clearInterval(simInterval);
    showToast(data.message);
    loadMissions();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function startGpsSimulation(prestId, latD, lngD, latA, lngA) {
  if (simInterval) clearInterval(simInterval);
  let step = 0;
  const totalSteps = 12;
  showToast('Simulation GPS démarrée ! Le camion avance en direct sur la carte du client.');
  simInterval = setInterval(async () => {
    step++;
    const t = Math.min(1, step / totalSteps);
    const lat = latD + (latA - latD) * t;
    const lng = lngD + (lngA - lngD) * t;
    const phase = t < 0.2 ? 'APPROCHE_DEPART' : (t < 0.35 ? 'CHARGEMENT' : 'EN_ROUTE_ARRIVEE');
    try {
      await terFetch(`/terrain/prestations/${prestId}/position`, {
        method: 'POST',
        body: JSON.stringify({ latitude: lat, longitude: lng, vitesseKmh: 36, phaseTrajet: phase })
      });
    } catch (e) {}
    if (step >= totalSteps) {
      clearInterval(simInterval);
      showToast('Camion arrivé à destination sur la carte !');
    }
  }, 2000);
}

function sendRealGps(prestId) {
  if (!navigator.geolocation) {
    showToast('GPS non supporté sur cet appareil.', 'error');
    return;
  }
  navigator.geolocation.getCurrentPosition(async pos => {
    try {
      await terFetch(`/terrain/prestations/${prestId}/position`, {
        method: 'POST',
        body: JSON.stringify({
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
          vitesseKmh: 30,
          phaseTrajet: 'EN_ROUTE_ARRIVEE'
        })
      });
      showToast('Position GPS réelle envoyée au client et au Back-Office !');
    } catch (err) {
      showToast(err.message, 'error');
    }
  }, () => showToast('Impossible de capter le GPS.', 'error'));
}

async function declareCash(prestId) {
  const montant = document.getElementById(`cash-${prestId}`).value;
  try {
    const data = await terFetch(`/terrain/prestations/${prestId}/paiement-especes`, {
      method: 'POST',
      body: JSON.stringify({ montant })
    });
    showToast(data.message);
    loadMissions();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function submitIncident(e) {
  e.preventDefault();
  try {
    const data = await terFetch('/terrain/incidents', {
      method: 'POST',
      body: JSON.stringify({
        type: document.getElementById('incType').value,
        details: document.getElementById('incDetails').value
      })
    });
    document.getElementById('incDetails').value = '';
    showToast(data.message);
  } catch (err) {
    showToast(err.message, 'error');
  }
}
