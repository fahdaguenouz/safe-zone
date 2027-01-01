import { Injectable } from '@angular/core';
import { CanActivate, Router, UrlTree } from '@angular/router';
import { TokenStorageService } from '../../services/token-storage.service';

@Injectable({ providedIn: 'root' })
export class NoAuthGuard implements CanActivate {
  constructor(private tokenStorage: TokenStorageService, private router: Router) {}

  canActivate(): boolean | UrlTree {
    if (this.tokenStorage.getToken()) {
      return this.router.createUrlTree(['/products']);
    }
    return true;
  }
}