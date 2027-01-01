// auth.guard.ts
import { Injectable } from '@angular/core';
import { CanActivate, Router, ActivatedRouteSnapshot, UrlTree } from '@angular/router';
import { TokenStorageService } from '../../services/token-storage.service';

@Injectable({ providedIn: 'root' })
export class AuthGuard implements CanActivate {
  constructor(private tokenStorage: TokenStorageService, private router: Router) {}

  canActivate(route: ActivatedRouteSnapshot): boolean | UrlTree {
    const user = this.tokenStorage.getUser();

    // 1. Check if logged in
    if (!user) {
      return this.router.createUrlTree(['/login']);
    }

    // 2. Check for required roles (passed via route data)
    const expectedRole = route.data['expectedRole'];
    
    if (expectedRole && user.role !== expectedRole) {
      return this.router.createUrlTree(['/products']);
    }

    return true;
  }
}