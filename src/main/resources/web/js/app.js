let appDossiers = [];
let appRecs = [];
let appClient = null;
let selectedLogement = 'Appartement 3 pièces';
let historyFilter = 'ALL';
let activeDetailId = null;
let appPollTimer = null;

// Carte 3 étapes (par défaut Grand-Bassam -> Cocody)
let appOrderMap = null;
let appPickMode = 'depart';
let wDepartCoords = { lat: 5.2118, lng: -3.7388 }; // Grand-Bassam
let wArriveeCoords = { lat: 5.3572, lng: -3.9522 }; // Cocody Riviera 3
let wDepMarker = null, wArrMarker = null, wRouteLine = null;

// Carte Suivi GPS live
let liveGpsMap = null;
let liveTruckMarker = null;
let livePrestId = null;

document.addEventListener('DOMContentLoaded', () => {
  const tomorrow = new Date(Date.now() + 86400000).toISOString().split('T')[0];
  const dIn = document.getElementById('wDate');
  if (dIn) {
    dIn.min = new Date().toISOString().split('T')[0];
    dIn.value = tomorrow;
  }

  if (getClientToken() && getCurrentClient()) {
    enterAppShell();
  } else {
    showSplash();
  }
});

// ==================== 1, 2, 3 : SPLASH / AUTH ====================
function showSplash() {
  document.getElementById('screenSplash').classList.remove('hidden');
  document.getElementById('screenAuth').classList.add('hidden');
  document.getElementById('appShell').classList.add('hidden');
}

function showAuthScreen(mode) {
  document.getElementById('screenSplash').classList.add('hidden');
  document.getElementById('screenAuth').classList.remove('hidden');
  document.getElementById('appShell').classList.add('hidden');
  const isLogin = mode === 'login';
  document.getElementById('appLoginForm').classList.toggle('hidden', !isLogin);
  document.getElementById('appRegisterForm').classList.toggle('hidden', isLogin);
  document.getElementById('pillLogin').classList.toggle('active', isLogin);
  document.getElementById('pillRegister').classList.toggle('active', !isLogin);
}

function quickAppLogin(ident) {
  document.getElementById('appLoginIdent').value = ident;
  document.getElementById('appLoginPass').value = 'client2026';
  document.getElementById('appLoginForm').requestSubmit();
}

async function appLogin(e) {
  e.preventDefault();
  try {
    const res = await fetch(`${API}/auth/client/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        identifiant: document.getElementById('appLoginIdent').value,
        motDePasse: document.getElementById('appLoginPass').value
      })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Connexion impossible');
    saveClientSession(data.token, data.client);
    showToast('Bienvenue ' + data.client.nomComplet + ' !');
    enterAppShell();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function appRegister(e) {
  e.preventDefault();
  try {
    const res = await fetch(`${API}/auth/client/register`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        typeClient: document.getElementById('appRegType').value,
        nom: document.getElementById('appRegNom').value,
        prenom: document.getElementById('appRegPrenom').value,
        telephone: document.getElementById('appRegTel').value,
        email: document.getElementById('appRegEmail').value,
        adresse: document.getElementById('appRegAdresse').value,
        motDePasse: document.getElementById('appRegPass').value
      })
    });
    const data = await res.json();
    if (!res.ok) throw new Error(data.error || 'Inscription impossible');
    saveClientSession(data.token, data.client);
    showToast('Compte créé avec succès !');
    enterAppShell();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function appLogout() {
  if (appPollTimer) clearInterval(appPollTimer);
  logoutClient(false);
  showSplash();
  showToast('Vous êtes déconnecté.');
}

function enterAppShell() {
  document.getElementById('screenSplash').classList.add('hidden');
  document.getElementById('screenAuth').classList.add('hidden');
  document.getElementById('appShell').classList.remove('hidden');
  appClient = getCurrentClient();
  updateUserHeader();
  goView('dashboard');
  loadAppData();
  if (appPollTimer) clearInterval(appPollTimer);
  appPollTimer = setInterval(pollLiveGps, 4000);
}

function updateUserHeader() {
  if (!appClient) return;
  document.getElementById('dashGreeting').textContent = 'Bonjour, ' + (appClient.prenom || appClient.nom);
  document.getElementById('dashSubtitle').textContent = `${appClient.telephone} · ${appClient.email}`;
  const initials = (((appClient.prenom || '')[0] || '') + ((appClient.nom || '')[0] || 'A')).toUpperCase();
  document.getElementById('dashAvatar').textContent = initials;
  const mobAv = document.getElementById('mobileAvatar');
  if (mobAv) mobAv.textContent = initials;
}

function showSuccessAnim(title, subtitle) {
  const ov = document.getElementById('appSuccessOverlay');
  if (!ov) { showToast(subtitle || title); return; }
  document.getElementById('successTitle').textContent = title;
  document.getElementById('successSub').textContent = subtitle || '';
  // Reset SVG stroke animations
  const svg = ov.querySelector('.check-svg');
  if (svg) { const clone = svg.cloneNode(true); svg.parentNode.replaceChild(clone, svg); }
  ov.classList.add('open');
}

function closeSuccessAnim() {
  const ov = document.getElementById('appSuccessOverlay');
  if (ov) ov.classList.remove('open');
}

function radarTruckPinHtml() {
  return `
    <div class="gps-radar-wrap">
      <div class="gps-radar-ring"></div>
      <div class="gps-radar-ring r2"></div>
      <div class="gps-truck-core">${iconSvg('truck', 17).replace('margin-right:5px;', '').replace('class="ico"', '')}</div>
    </div>`;
}

// ==================== NAVIGATION 12 ÉCRANS ====================
function goView(view) {
  const views = ['dashboard', 'order', 'gps', 'detail', 'history', 'profile'];
  views.forEach(v => {
    const el = document.getElementById('view-' + v);
    if (el) {
      el.classList.toggle('hidden', v !== view);
      if (v === view) {
        el.classList.remove('view-enter');
        void el.offsetWidth;
        el.classList.add('view-enter');
      }
    }
  });

  ['dashboard', 'order', 'gps', 'history', 'profile'].forEach(k => {
    const isActive = k === view || (view === 'detail' && k === 'history');
    const rb = document.getElementById('rail-' + k);
    if (rb) rb.classList.toggle('active', isActive);
    const bb = document.getElementById('bnav-' + k);
    if (bb) bb.classList.toggle('active', isActive);
  });

  if (view === 'gps') renderLiveGpsView();
  if (view === 'history') renderHistoryList();
  if (view === 'profile') renderProfileView();
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

// ==================== CHARGEMENT DONNÉES ====================
async function loadAppData() {
  try {
    const data = await clientApiFetch('/client/dossiers');
    appClient = data.client || appClient;
    appDossiers = data.dossiers || [];
    appRecs = data.reclamations || [];
    updateUserHeader();
    renderDashboard();
    renderHistoryList();
    renderProfileView();
    if (!document.getElementById('view-gps').classList.contains('hidden')) {
      renderLiveGpsView();
    }
    if (activeDetailId && !document.getElementById('view-detail').classList.contains('hidden')) {
      openOrderDetail(activeDetailId);
    }
  } catch (err) {
    showToast(err.message, 'error');
  }
}

let lastSyncHash = '';

async function pollLiveGps() {
  if (!getClientToken()) return;
  try {
    const data = await clientApiFetch('/client/dossiers');
    const newDossiers = data.dossiers || [];
    const newRecs = data.reclamations || [];
    // Empreinte légère des statuts/devis/paiements pour détecter tout changement venant de JavaFX
    const hash = JSON.stringify(newDossiers.map(d => [
      d.id, d.statut,
      d.devis ? d.devis.statut : null,
      d.reservation ? d.reservation.statut : null,
      d.prestation ? d.prestation.etat : null,
      d.totalPaye
    ])) + '|' + newRecs.length;

    appDossiers = newDossiers;
    appRecs = newRecs;

    if (lastSyncHash && hash !== lastSyncHash) {
      renderDashboard();
      renderHistoryList();
      renderProfileView();
      if (activeDetailId && !document.getElementById('view-detail').classList.contains('hidden')) {
        openOrderDetail(activeDetailId);
      }
      if (!document.getElementById('view-gps').classList.contains('hidden')) {
        renderLiveGpsView();
      }
      showToast('Mise à jour reçue depuis la plateforme AllôCamion !');
    }
    lastSyncHash = hash;

    if (livePrestId && liveTruckMarker) {
      const d = appDossiers.find(x => x.prestation && x.prestation.id === livePrestId);
      if (d && d.prestation && d.prestation.positionGps) {
        const p = d.prestation.positionGps;
        liveTruckMarker.setLatLng([p.latitude, p.longitude]);
        const el = document.getElementById('liveGpsBannerText');
        if (el) {
          el.innerHTML = `${iconSvg('truck')}<strong>${formatPhaseLabel(p.phaseTrajet)}</strong> · ${Math.round(p.vitesseKmh)} km/h · Mis à jour : ${p.horodatage}`;
        }
      }
    }
  } catch (e) {}
}

// ==================== 4. TABLEAU DE BORD ====================
function renderDashboard() {
  const nbCmd = appDossiers.length;
  const nbEnCours = appDossiers.filter(d => !d.prestation || d.prestation.etat !== 'TERMINEE').length;
  const totalReste = appDossiers.reduce((sum, d) => sum + Number(d.resteAPayer || 0), 0);
  const k1 = document.getElementById('kpiTotalCmd'); if (k1) k1.textContent = nbCmd;
  const k2 = document.getElementById('kpiEnCours'); if (k2) k2.textContent = nbEnCours;
  const k3 = document.getElementById('kpiReste'); if (k3) k3.textContent = totalReste > 0 ? Math.round(totalReste).toLocaleString('fr-FR') + ' F' : '0 F';

  const activeMission = appDossiers.find(d => d.prestation && (d.prestation.etat === 'EN_PREPARATION' || d.prestation.etat === 'EN_COURS'));
  const banner = document.getElementById('dashLiveBanner');
  if (activeMission) {
    const p = activeMission.prestation;
    banner.classList.remove('hidden');
    banner.innerHTML = `
      <div>
        <div class="live-pulse"><span class="live-dot"></span> SUIVI EN DIRECT ACTIF</div>
        <strong style="font-size:1.08rem;display:block;">${activeMission.adresseDepart} → ${activeMission.adresseArrivee}</strong>
        <div style="font-size:0.84rem;color:#DDF3ED;margin-top:3px;">${p.vehicule} · Chauffeur : ${p.chauffeurNom} · PIN : <strong>${p.codeConfirmation}</strong></div>
      </div>
      <button class="btn btn-accent btn-sm" onclick="goView('gps')">Voir le camion sur la carte →</button>
    `;
  } else {
    banner.classList.add('hidden');
  }

  const recentBox = document.getElementById('dashRecentList');
  if (!appDossiers.length) {
    recentBox.innerHTML = '<div class="card"><p style="margin:0;color:var(--muted);">Aucune commande pour le moment. Cliquez sur "Où déménagez-vous ?" pour commencer.</p></div>';
    return;
  }
  recentBox.innerHTML = appDossiers.slice(0, 3).map(renderOrderSummaryCard).join('');
}

function renderOrderSummaryCard(d) {
  const total = d.devis ? formatFcfa(d.devis.montantTotal) : 'Devis en cours';
  return `
    <div class="card" style="cursor:pointer;padding:16px;" onclick="openOrderDetail(${d.id})">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:10px;flex-wrap:wrap;">
        <div>
          <span style="font-size:0.76rem;font-weight:800;color:var(--primary);">${d.reference}</span>
          <strong style="display:block;font-size:0.98rem;margin:2px 0;color:var(--primary-dark);">${d.adresseDepart} → ${d.adresseArrivee}</strong>
          <div style="font-size:0.82rem;color:var(--muted);">${d.dateSouhaitee} · ${d.typeLogement} · <strong>${total}</strong></div>
        </div>
        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:6px;">
          <span class="badge ${badgeClass(d.statut)}">${d.statut}</span>
          <span style="font-size:0.78rem;font-weight:700;color:var(--primary);">Voir le détail →</span>
        </div>
      </div>
    </div>`;
}

// ==================== 5, 6, 7. COMMANDE EN 3 ÉTAPES ====================
function startNewOrder(prefillLogement) {
  goView('order');
  setOrderStep(1);
  if (prefillLogement) {
    selectedLogement = prefillLogement;
  }
}

function selectLogement(el, label, vol) {
  document.querySelectorAll('#vehOptionGrid .veh-option').forEach(x => x.classList.remove('selected'));
  el.classList.add('selected');
  selectedLogement = label;
  document.getElementById('wVolume').value = vol;
}

function setOrderStep(step) {
  if (step === 3) {
    const dep = document.getElementById('wDepart').value.trim();
    const arr = document.getElementById('wArrivee').value.trim();
    if (!dep || !arr) {
      showToast('Veuillez renseigner les adresses de départ et d\'arrivée.', 'error');
      step = 2;
    } else {
      fillOrderRecap();
    }
  }
  [1, 2, 3].forEach(s => {
    document.getElementById('orderStep' + s).classList.toggle('hidden', s !== step);
    const pill = document.getElementById('stepPill' + s);
    pill.classList.toggle('active', s === step);
    pill.classList.toggle('done', s < step);
  });
  if (step === 2) {
    setTimeout(initAppOrderMap, 70);
  }
}

function initAppOrderMap() {
  if (typeof L === 'undefined') return;
  if (!appOrderMap) {
    appOrderMap = L.map('appOrderMap').setView([5.28, -3.86], 11);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '&copy; OpenStreetMap' }).addTo(appOrderMap);
    appOrderMap.on('click', (e) => {
      if (appPickMode === 'depart') {
        wDepartCoords = { lat: e.latlng.lat, lng: e.latlng.lng };
        showToast('Point de départ placé !');
      } else {
        wArriveeCoords = { lat: e.latlng.lat, lng: e.latlng.lng };
        showToast('Point d\'arrivée placé !');
      }
      refreshAppOrderMarkers();
    });
  }
  appOrderMap.invalidateSize();
  refreshAppOrderMarkers();
}

function setAppPickMode(m) {
  appPickMode = m;
  showToast(m === 'depart' ? 'Cliquez sur la carte pour le DÉPART' : 'Cliquez sur la carte pour l\'ARRIVÉE');
}

function useAppGps() {
  if (!navigator.geolocation) { showToast('GPS non disponible.', 'error'); return; }
  navigator.geolocation.getCurrentPosition(pos => {
    if (appPickMode === 'depart') wDepartCoords = { lat: pos.coords.latitude, lng: pos.coords.longitude };
    else wArriveeCoords = { lat: pos.coords.latitude, lng: pos.coords.longitude };
    if (appOrderMap) appOrderMap.setView([pos.coords.latitude, pos.coords.longitude], 14);
    refreshAppOrderMarkers();
    showToast('Position GPS capturée !');
  }, () => showToast('Impossible de capter votre GPS.', 'error'));
}

function refreshAppOrderMarkers() {
  if (!appOrderMap) return;
  if (wDepMarker) appOrderMap.removeLayer(wDepMarker);
  if (wArrMarker) appOrderMap.removeLayer(wArrMarker);
  if (wRouteLine) appOrderMap.removeLayer(wRouteLine);

  wDepMarker = L.circleMarker([wDepartCoords.lat, wDepartCoords.lng], { radius: 9, color: '#17524E', fillColor: '#10B981', fillOpacity: 1 }).addTo(appOrderMap).bindPopup('Départ');
  wArrMarker = L.circleMarker([wArriveeCoords.lat, wArriveeCoords.lng], { radius: 9, color: '#B87B42', fillColor: '#D2955A', fillOpacity: 1 }).addTo(appOrderMap).bindPopup('Arrivée');
  wRouteLine = L.polyline([[wDepartCoords.lat, wDepartCoords.lng], [wArriveeCoords.lat, wArriveeCoords.lng]], { color: '#17524E', weight: 3, dashArray: '6 6' }).addTo(appOrderMap);

  const km = haversineKm(wDepartCoords.lat, wDepartCoords.lng, wArriveeCoords.lat, wArriveeCoords.lng);
  document.getElementById('wDistPreview').textContent = `Distance estimée : ${km} km`;
}

function fillOrderRecap() {
  const km = haversineKm(wDepartCoords.lat, wDepartCoords.lng, wArriveeCoords.lat, wArriveeCoords.lng);
  document.getElementById('wRecapBox').innerHTML = `
    <div><strong>Trajet :</strong> ${document.getElementById('wDepart').value} → ${document.getElementById('wArrivee').value} (<strong>${km} km</strong>)</div>
    <div><strong>Date souhaitée :</strong> ${document.getElementById('wDate').value}</div>
    <div><strong>Logement &amp; Volume :</strong> ${selectedLogement} (${document.getElementById('wVolume').value} m³)</div>
    <div><strong>Biens :</strong> ${document.getElementById('wBiens').value || 'Non précisé'}</div>
    <div><strong>Services :</strong> ${document.getElementById('wServices').value}</div>
  `;
}

async function confirmAppOrder() {
  try {
    const data = await clientApiFetch('/client/demandes', {
      method: 'POST',
      body: JSON.stringify({
        adresseDepart: document.getElementById('wDepart').value,
        repereDepart: document.getElementById('wRepDepart').value,
        adresseArrivee: document.getElementById('wArrivee').value,
        repereArrivee: document.getElementById('wRepArrivee').value,
        latDepart: wDepartCoords.lat,
        lngDepart: wDepartCoords.lng,
        latArrivee: wArriveeCoords.lat,
        lngArrivee: wArriveeCoords.lng,
        dateSouhaitee: document.getElementById('wDate').value,
        typeLogement: selectedLogement,
        volumeEstimatif: document.getElementById('wVolume').value,
        servicesComplementaires: document.getElementById('wServices').value,
        descriptionBiens: document.getElementById('wBiens').value || 'Mobilier standard',
        observations: document.getElementById('wObs').value
      })
    });
    showSuccessAnim('Commande envoyée !', data.message);
    await loadAppData();
    openOrderDetail(data.id);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

// ==================== 9. SUIVI GPS EN DIRECT ====================
function renderLiveGpsView() {
  const box = document.getElementById('gpsLiveContainer');
  if (liveGpsMap) { try { liveGpsMap.remove(); } catch (e) {} liveGpsMap = null; liveTruckMarker = null; livePrestId = null; }

  const active = appDossiers.find(d => d.prestation && (d.prestation.etat === 'EN_PREPARATION' || d.prestation.etat === 'EN_COURS'));
  if (!active) {
    box.innerHTML = `
      <div class="card" style="text-align:center;padding:34px;">
        <h3 style="margin-top:0;color:var(--primary-dark);">Aucun camion en déplacement actuellement</h3>
        <p style="color:var(--muted);margin-bottom:16px;">Le suivi GPS en direct s'active automatiquement dès que votre chauffeur démarre l'approche vers votre domicile.</p>
        <button class="btn btn-primary btn-sm" onclick="startNewOrder()">Passer une nouvelle commande</button>
      </div>`;
    return;
  }

  const p = active.prestation;
  livePrestId = p.id;
  const shareUrl = `suivi.html?token=${encodeURIComponent(p.shareToken)}`;
  box.innerHTML = `
    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
        <div>
          <span style="font-size:0.78rem;font-weight:800;color:var(--primary);">${active.reference}</span>
          <h3 style="margin:2px 0;color:var(--primary-dark);">${active.adresseDepart} → ${active.adresseArrivee}</h3>
        </div>
        <span class="badge badge-warn">${p.etat}</span>
      </div>

      <div id="liveGpsBannerText" style="background:var(--primary-light);padding:10px 14px;border-radius:12px;margin-bottom:12px;font-size:0.88rem;color:var(--primary-dark);">
        ${p.positionGps ? `${iconSvg('truck')}<strong>${formatPhaseLabel(p.positionGps.phaseTrajet)}</strong> · ${Math.round(p.positionGps.vitesseKmh)} km/h · Mis à jour : ${p.positionGps.horodatage}` : `${iconSvg('radio')}En attente du signal GPS du chauffeur...`}
      </div>

      <div id="appLiveMap" class="map-box" style="height:360px;margin-bottom:14px;"></div>

      <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px;">
        <div>
          <strong>Chauffeur :</strong> ${p.chauffeurNom} · ${p.vehicule}<br/>
          <div class="pin-box" style="margin-top:8px;">${iconSvg('key')}Code PIN fin de mission : <span style="font-size:1.08rem;letter-spacing:2px;">${p.codeConfirmation}</span></div>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          ${p.chauffeurTel ? `<a class="btn btn-primary btn-sm" href="tel:${p.chauffeurTel}">${iconSvg('phone')}Appeler</a>` : ''}
          <a class="btn btn-outline btn-sm" href="${shareUrl}" target="_blank">${iconSvg('share')}Partager (WhatsApp)</a>
        </div>
      </div>
    </div>`;

  setTimeout(() => {
    const el = document.getElementById('appLiveMap');
    if (!el || typeof L === 'undefined') return;
    const latD = active.geo ? active.geo.latDepart : 5.3572;
    const lngD = active.geo ? active.geo.lngDepart : -3.9522;
    const latA = active.geo ? active.geo.latArrivee : 5.3947;
    const lngA = active.geo ? active.geo.lngArrivee : -3.9874;
    const latT = p.positionGps ? p.positionGps.latitude : latD;
    const lngT = p.positionGps ? p.positionGps.longitude : lngD;

    liveGpsMap = L.map(el).setView([latT, lngT], 13);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { attribution: '&copy; OpenStreetMap' }).addTo(liveGpsMap);
    L.circleMarker([latD, lngD], { radius: 8, color: '#17524E', fillColor: '#10B981', fillOpacity: 1 }).addTo(liveGpsMap).bindPopup('Départ');
    L.circleMarker([latA, lngA], { radius: 8, color: '#B87B42', fillColor: '#D2955A', fillOpacity: 1 }).addTo(liveGpsMap).bindPopup('Arrivée');
    L.polyline([[latD, lngD], [latA, lngA]], { color: '#17524E', weight: 4, className: 'flowing-route' }).addTo(liveGpsMap);
    const icon = L.divIcon({ html: radarTruckPinHtml(), className: '', iconSize: [44, 44], iconAnchor: [22, 22] });
    liveTruckMarker = L.marker([latT, lngT], { icon }).addTo(liveGpsMap);
    liveGpsMap.fitBounds([[latD, lngD], [latA, lngA], [latT, lngT]], { padding: [32, 32] });
  }, 60);
}

// ==================== 10. DÉTAIL DE COMMANDE ====================
function openOrderDetail(demandeId) {
  activeDetailId = demandeId;
  const d = appDossiers.find(x => x.id === demandeId);
  if (!d) { goView('history'); return; }
  goView('detail');
  document.getElementById('detailTitle').textContent = `Commande ${d.reference}`;
  document.getElementById('detailSub').textContent = `${d.adresseDepart} → ${d.adresseArrivee} · ${d.dateSouhaitee}`;

  let devisHtml = '';
  if (d.devis) {
    const dv = d.devis;
    const rows = (dv.lignes || []).map(l => `<tr><td>${l.designation}</td><td>${l.quantite}</td><td><strong>${formatFcfa(l.sousTotal)}</strong></td></tr>`).join('');
    devisHtml = `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <h3 style="margin:0;color:var(--primary-dark);">Devis ${dv.reference}</h3>
          <span class="badge ${badgeClass(dv.statut)}">${dv.statut}</span>
        </div>
        ${rows ? `<table class="data-table"><thead><tr><th>Prestation</th><th>Qté</th><th>Montant</th></tr></thead><tbody>${rows}</tbody></table>` : ''}
        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;flex-wrap:wrap;gap:8px;">
          <strong style="font-size:1.12rem;color:var(--primary-dark);">Total TTC : ${formatFcfa(dv.montantTotal)}</strong>
          ${dv.statut === 'EMIS' ? `<div style="display:flex;gap:8px;"><button class="btn btn-primary btn-sm" onclick="appDecideDevis(${dv.id}, true)">Accepter le devis</button><button class="btn btn-danger btn-sm" onclick="appDecideDevis(${dv.id}, false)">Refuser</button></div>` : ''}
        </div>
      </div>`;
  }

  let payHtml = '';
  if (d.reservation) {
    const r = d.reservation;
    const list = (d.paiements || []).map(p => `
      <div style="display:flex;justify-content:space-between;font-size:0.84rem;padding:6px 0;border-bottom:1px solid var(--border);">
        <span>${p.reference} (${p.modePaiement}${p.operateur ? ' · ' + p.operateur : ''})</span>
        <strong>${formatFcfa(p.montantPaye)}</strong>
      </div>`).join('');
    payHtml = `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
          <h3 style="margin:0;color:var(--primary-dark);">${iconSvg('calendar')}Réservation ${r.reference}</h3>
          <span class="badge ${badgeClass(r.statut)}">${r.statut}</span>
        </div>
        <div style="font-size:0.86rem;color:var(--muted);margin-bottom:10px;">Créneau : ${r.dateHeureDebut} → ${r.dateHeureFin}</div>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div style="font-size:0.88rem;">Payé : <strong>${formatFcfa(d.totalPaye)}</strong> · Reste : <strong>${formatFcfa(d.resteAPayer)}</strong></div>
          ${d.resteAPayer > 0 ? `<button class="btn btn-accent btn-sm" onclick="openAppPayModal(${r.id}, '${r.reference}', ${d.devis ? d.devis.montantTotal : 0}, ${d.resteAPayer})">${iconSvg('card')}Payer maintenant</button>` : '<span class="badge badge-ok">Soldé</span>'}
        </div>
        ${list ? `<div style="margin-top:10px;">${list}</div>` : ''}
      </div>`;
  }

  let prestHtml = '';
  if (d.prestation) {
    const p = d.prestation;
    const steps = ['PLANIFIEE', 'EN_PREPARATION', 'EN_COURS', 'TERMINEE'];
    const labels = ['Planifiée', 'Préparation', 'En cours', 'Terminée'];
    const idx = steps.indexOf(p.etat);
    const pct = [14, 42, 72, 98][Math.max(0, idx)] || 14;
    const tl = steps.map((s, i) => `<div class="tl-step ${i < idx ? 'done' : (i === idx ? 'active' : '')}">${i + 1}. ${labels[i]}</div>`).join('');
    prestHtml = `
      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <h3 style="margin:0;color:var(--primary-dark);">${iconSvg('truck')}Avancement du déménagement</h3>
          <span class="badge ${badgeClass(p.etat)}">${p.etat}</span>
        </div>
        <div class="tl-road-bar">
          <div class="tl-road-fill" style="width:${pct}%;"></div>
          <div class="tl-road-truck" style="left:${pct}%;">${iconSvg('truck', 14).replace('class="ico"', '')}</div>
        </div>
        <div class="timeline">${tl}</div>
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;">
          <div class="pin-box">${iconSvg('key')}Code PIN : ${p.codeConfirmation}</div>
          ${(p.etat === 'EN_PREPARATION' || p.etat === 'EN_COURS') ? `<button class="btn btn-primary btn-sm" onclick="goView('gps')">Ouvrir la carte GPS →</button>` : ''}
        </div>
      </div>`;
  }

  document.getElementById('orderDetailContainer').innerHTML = `
    <div class="card">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
        <strong>Informations générales</strong>
        <span class="badge ${badgeClass(d.statut)}">${d.statut}</span>
      </div>
      <div style="font-size:0.88rem;line-height:1.7;color:#334155;">
        <div><strong>Logement :</strong> ${d.typeLogement} (${d.volumeEstimatif} m³)</div>
        <div><strong>Biens :</strong> ${d.descriptionBiens}</div>
        <div><strong>Services :</strong> ${d.servicesComplementaires || 'Standard'}</div>
      </div>
    </div>
    ${devisHtml}${payHtml}${prestHtml}
  `;
}

async function appDecideDevis(devisId, accept) {
  try {
    const data = await clientApiFetch(`/client/devis/${devisId}/${accept ? 'accepter' : 'refuser'}`, { method: 'POST' });
    if (accept) showSuccessAnim('Devis accepté !', data.message);
    else showToast(data.message);
    loadAppData();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

// ==================== 8. PAIEMENT SÉCURISÉ ====================
function openAppPayModal(resId, resRef, total, reste) {
  document.getElementById('apResId').value = resId;
  const acompte = Math.min(reste, Math.round(total * 0.30));
  document.getElementById('apSummary').innerHTML = `Réservation <strong>${resRef}</strong><br/>Reste à payer : <strong>${formatFcfa(reste)}</strong> (Acompte 30 % : ${formatFcfa(acompte)})`;
  document.getElementById('appPayModal').classList.add('open');
  toggleAppPayMode();
}

function closeAppPayModal() {
  document.getElementById('appPayModal').classList.remove('open');
}

function toggleAppPayMode() {
  document.getElementById('apMobileFields').classList.toggle('hidden', document.getElementById('apMode').value !== 'MOBILE_MONEY');
}

function selectOperator(el, opCode) {
  document.querySelectorAll('.op-grid .op-card').forEach(c => c.classList.remove('selected'));
  el.classList.add('selected');
  document.getElementById('apOperateur').value = opCode;
}

async function submitAppPayment(e) {
  e.preventDefault();
  try {
    const data = await clientApiFetch('/client/paiements', {
      method: 'POST',
      body: JSON.stringify({
        idReservation: document.getElementById('apResId').value,
        typeMontant: document.getElementById('apTypeMontant').value,
        modePaiement: document.getElementById('apMode').value,
        operateur: document.getElementById('apOperateur').value,
        otp: document.getElementById('apOtp').value
      })
    });
    closeAppPayModal();
    showSuccessAnim('Paiement confirmé !', data.message);
    loadAppData();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

// ==================== 11. HISTORIQUE DES COMMANDES ====================
function filterHistory(f) {
  historyFilter = f;
  document.getElementById('fltAll').classList.toggle('active', f === 'ALL');
  document.getElementById('fltActive').classList.toggle('active', f === 'ACTIVE');
  document.getElementById('fltDone').classList.toggle('active', f === 'DONE');
  renderHistoryList();
}

function renderHistoryList() {
  const box = document.getElementById('historyListContainer');
  const filtered = appDossiers.filter(d => {
    if (historyFilter === 'DONE') return d.prestation && d.prestation.etat === 'TERMINEE';
    if (historyFilter === 'ACTIVE') return !d.prestation || d.prestation.etat !== 'TERMINEE';
    return true;
  });
  box.innerHTML = filtered.length
    ? filtered.map(renderOrderSummaryCard).join('')
    : '<div class="card"><p style="margin:0;color:var(--muted);">Aucune commande dans cette catégorie.</p></div>';
}

// ==================== 12. PROFIL & PARAMÈTRES (SAV) ====================
function renderProfileView() {
  if (!appClient) return;
  document.getElementById('profileInfoCard').innerHTML = `
    <h3 style="margin-top:0;color:var(--primary-dark);">Mon profil client</h3>
    <div style="font-size:0.9rem;line-height:1.8;">
      <div><strong>Nom complet :</strong> ${appClient.nomComplet}</div>
      <div><strong>Type :</strong> ${appClient.typeClient}</div>
      <div><strong>Téléphone :</strong> ${appClient.telephone}</div>
      <div><strong>Email :</strong> ${appClient.email}</div>
      <div><strong>Adresse :</strong> ${appClient.adresse}</div>
    </div>`;

  const sel = document.getElementById('appRecPrest');
  const prests = appDossiers.filter(d => d.prestation);
  sel.innerHTML = prests.length
    ? prests.map(d => `<option value="${d.prestation.id}">${d.reference} - ${d.adresseDepart} → ${d.adresseArrivee}</option>`).join('')
    : '<option value="">Aucune prestation</option>';

  const list = document.getElementById('appRecList');
  list.innerHTML = appRecs.length
    ? appRecs.map(r => `
        <div style="padding:10px 0;border-top:1px solid var(--border);font-size:0.86rem;">
          <div style="display:flex;justify-content:space-between;"><strong>${r.reference} (${r.dateEnregistrement})</strong><span class="badge ${badgeClass(r.statut)}">${r.statut}</span></div>
          <div style="margin:4px 0;">${r.description}</div>
          <div style="color:var(--primary-dark);"><strong>Réponse :</strong> ${r.commentaireTraitement || 'En cours.'}</div>
        </div>`).join('')
    : '<p style="margin:0;color:var(--muted);font-size:0.86rem;">Aucune réclamation déposée.</p>';
}

async function submitAppReclamation(e) {
  e.preventDefault();
  const idPrestation = document.getElementById('appRecPrest').value;
  if (!idPrestation) { showToast('Aucune prestation disponible.', 'error'); return; }
  try {
    const data = await clientApiFetch('/client/reclamations', {
      method: 'POST',
      body: JSON.stringify({ idPrestation, description: document.getElementById('appRecDesc').value })
    });
    document.getElementById('appRecDesc').value = '';
    showToast(data.message);
    loadAppData();
  } catch (err) {
    showToast(err.message, 'error');
  }
}
