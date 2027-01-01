import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { map, Observable, shareReplay } from 'rxjs';
import { environment } from '../environments/environment';

/** Returns why this file cannot be uploaded, or null when it is fine. */
export function imageFileError(file: File): string | null {
  if (!/^image\/(jpeg|png)$/.test(file.type)) return `${file.name} is not a JPG or PNG image`;
  if (file.size > 2 * 1024 * 1024) return `${file.name} exceeds 2MB limit`;
  return null;
}

@Injectable({ providedIn: 'root' })
export class MediaService {
  private mediaUrlCache = new Map<string, Observable<string>>();

  constructor(private http: HttpClient) {}

  uploadImage(file: File): Observable<string[]> {
    const formData = new FormData();
    formData.append('file', file);
    return this.http.post<string[]>(`${environment.gatewayUrl}/api/media/upload`, formData);
  }

  buildMediaUrl(mediaId: string): Observable<string> {
    const cached = this.mediaUrlCache.get(mediaId);
    if (cached) return cached;
    const observableBlobUrl = this.http
      .get(`${environment.gatewayUrl}/api/media/${mediaId}`, { responseType: 'blob' })
      .pipe(map(URL.createObjectURL), shareReplay(1));

    this.mediaUrlCache.set(mediaId, observableBlobUrl);
    return observableBlobUrl;
  }
}
