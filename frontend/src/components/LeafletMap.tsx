import { useEffect, useRef } from 'react';
import L from 'leaflet';
import { AssetDto, PermitDto, TicketDto } from '../lib/api';

interface LeafletMapProps {
  center: [number, number];
  zoom?: number;
  assets?: AssetDto[];
  permits?: PermitDto[];
  tickets?: TicketDto[];
  pickedPoint?: [number, number] | null;
  onMapClick?: (lat: number, lng: number) => void;
  heightClass?: string;
}

export function LeafletMap({
  center,
  zoom = 15,
  assets = [],
  permits = [],
  tickets = [],
  pickedPoint,
  onMapClick,
  heightClass = 'h-80',
}: LeafletMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerGroupRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;
    const map = L.map(containerRef.current).setView(center, zoom);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);
    const lg = L.layerGroup().addTo(map);
    mapRef.current = map;
    layerGroupRef.current = lg;

    return () => {
      map.remove();
      mapRef.current = null;
      layerGroupRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    const handler = (e: L.LeafletMouseEvent) => {
      onMapClick?.(e.latlng.lat, e.latlng.lng);
    };
    map.on('click', handler);
    return () => {
      map.off('click', handler);
    };
  }, [onMapClick]);

  useEffect(() => {
    const map = mapRef.current;
    const lg = layerGroupRef.current;
    if (!map || !lg) return;
    lg.clearLayers();

    assets.forEach((asset) => {
      try {
        const layer = L.geoJSON(asset.geometry as GeoJSON.GeoJsonObject, {
          style: {
            color: asset.retentionStatus === 'FREEZE_ACTIVE' ? '#dc2626' : '#0284c7',
            weight: 3,
            fillOpacity: 0.25,
          },
        }).bindPopup(
          `<div style="font-size:12px"><strong>${asset.assetCode}</strong><br/>${asset.name}<br/>Contractor: ${asset.contractorName}<br/>Locked: INR ${Number(asset.lockedRetentionInr).toLocaleString()}</div>`
        );
        lg.addLayer(layer);
      } catch {
        L.circleMarker([asset.centroidLat, asset.centroidLng], {
          radius: 8,
          color: '#0284c7',
        }).addTo(lg);
      }
    });

    permits.forEach((p) => {
      try {
        const layer = L.geoJSON(p.geometry as GeoJSON.GeoJsonObject, {
          style: {
            color: '#d97706',
            dashArray: '5,5',
            weight: 2,
            fillOpacity: 0.2,
          },
        }).bindPopup(
          `<div style="font-size:12px"><strong>Utility Permit: ${p.permitNumber}</strong><br/>${p.agencyName} (${p.utilityType})</div>`
        );
        lg.addLayer(layer);
      } catch {
        // ignore invalid geometry
      }
    });

    tickets.forEach((t) => {
      const color =
        t.state === 'VERIFIED_RELEASE'
          ? '#059669'
          : t.state === 'FREEZE_ACTIVE' || t.state === 'NOTICE_ISSUED'
          ? '#dc2626'
          : '#f59e0b';
      const marker = L.circleMarker([t.lat, t.lng], {
        radius: 9,
        color,
        fillColor: color,
        fillOpacity: 0.75,
        weight: 2,
      }).bindPopup(
        `<div style="font-size:12px"><strong>${t.ticketCode}</strong> (${t.state})<br/>${t.title}<br/>Confirmations: ${t.confirmationCount}<br/>Attribution: ${t.attribution}</div>`
      );
      lg.addLayer(marker);
    });

    if (pickedPoint) {
      L.circleMarker(pickedPoint, {
        radius: 7,
        color: '#4f46e5',
        fillColor: '#6366f1',
        fillOpacity: 0.9,
      })
        .bindTooltip('Selected Coordinate')
        .addTo(lg);
    }

    map.setView(center, zoom);
  }, [assets, permits, tickets, pickedPoint, center, zoom]);

  return (
    <div
      ref={containerRef}
      className={`w-full ${heightClass} rounded-lg border border-slate-200 overflow-hidden shadow-inner`}
    />
  );
}
