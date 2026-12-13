import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect } from 'react';
import { Circle, MapContainer, Marker, Popup, TileLayer, useMap, useMapEvents } from 'react-leaflet';
import { DEFAULT_CENTER, fmtINR } from '../utils.js';

// Markers are plain HTML (divIcon), so no image files are needed.
const priceIcon = (label, tone = 'amber') =>
  L.divIcon({
    className: '',
    html: `<div class="pin pin-${tone}"><span>${label}</span></div>`,
    iconSize: [64, 36],
    iconAnchor: [32, 36],
    popupAnchor: [0, -34],
  });

const homeIcon = L.divIcon({
  className: '',
  html: '<div class="pin-home">🏠</div>',
  iconSize: [34, 34],
  iconAnchor: [17, 17],
});

const venueIcon = L.divIcon({
  className: '',
  html: '<div class="pin-venue">📍</div>',
  iconSize: [34, 34],
  iconAnchor: [17, 32],
});

function Tiles() {
  return (
    <TileLayer
      attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors'
      url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
    />
  );
}

function FitBounds({ points }) {
  const map = useMap();
  useEffect(() => {
    if (points.length === 1) map.setView(points[0], 14);
    else if (points.length > 1) map.fitBounds(points, { padding: [40, 40], maxZoom: 15 });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [JSON.stringify(points)]);
  return null;
}

/** Map of shifts with price pins. */
export function ShiftsMap({ shifts, home, onSelect, height = 420 }) {
  const points = shifts.map((s) => [s.lat, s.lng]);
  if (home?.lat != null) points.push([home.lat, home.lng]);
  const center = points[0] || [DEFAULT_CENTER.lat, DEFAULT_CENTER.lng];
  return (
    <div className="map-wrap" style={{ height }}>
      <MapContainer center={center} zoom={13} scrollWheelZoom style={{ height: '100%' }}>
        <Tiles />
        <FitBounds points={points} />
        {home?.lat != null && <Marker position={[home.lat, home.lng]} icon={homeIcon} />}
        {shifts.map((s) => (
          <Marker
            key={s.id}
            position={[s.lat, s.lng]}
            icon={priceIcon(fmtINR(s.pay), s.match && !s.match.eligible ? 'gray' : 'amber')}
            eventHandlers={{ click: () => onSelect?.(s) }}
          >
            <Popup>
              <strong>{s.title}</strong>
              <br />
              {s.businessName}
            </Popup>
          </Marker>
        ))}
      </MapContainer>
    </div>
  );
}

/** Single venue with the check-in radius drawn around it. */
export function VenueMap({ lat, lng, radius, height = 220 }) {
  return (
    <div className="map-wrap" style={{ height }}>
      <MapContainer center={[lat, lng]} zoom={15} scrollWheelZoom={false} style={{ height: '100%' }}>
        <Tiles />
        <Marker position={[lat, lng]} icon={venueIcon} />
        {radius && <Circle center={[lat, lng]} radius={radius} pathOptions={{ color: '#6d5dfc', weight: 1, fillOpacity: 0.08 }} />}
      </MapContainer>
    </div>
  );
}

function ClickToPick({ onPick }) {
  useMapEvents({ click: (e) => onPick({ lat: round(e.latlng.lat), lng: round(e.latlng.lng) }) });
  return null;
}

function Recenter({ value }) {
  const map = useMap();
  useEffect(() => {
    if (value?.lat != null) map.setView([value.lat, value.lng], Math.max(map.getZoom(), 14));
  }, [value?.lat, value?.lng, map]);
  return null;
}

const round = (n) => Math.round(n * 1e6) / 1e6;

/** Tap the map to choose a location. */
export function LocationPicker({ value, onChange, height = 260 }) {
  const center = value?.lat != null ? [value.lat, value.lng] : [DEFAULT_CENTER.lat, DEFAULT_CENTER.lng];
  return (
    <div className="map-wrap" style={{ height }}>
      <MapContainer center={center} zoom={value?.lat != null ? 15 : 13} style={{ height: '100%' }}>
        <Tiles />
        <ClickToPick onPick={onChange} />
        <Recenter value={value} />
        {value?.lat != null && <Marker position={[value.lat, value.lng]} icon={venueIcon} />}
      </MapContainer>
    </div>
  );
}
