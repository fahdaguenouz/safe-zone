import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, provideRouter, UrlTree } from '@angular/router';
import { TokenStorageService } from '../../services/token-storage.service';
import { AuthGuard } from './auth.guard';
import { NoAuthGuard } from './no-auth.guard';

describe('Route guards', () => {
  const tokenStorage = jasmine.createSpyObj('TokenStorageService', ['getUser', 'getToken']);
  const sellerRoute = { data: { expectedRole: 'SELLER' } } as unknown as ActivatedRouteSnapshot;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: TokenStorageService, useValue: tokenStorage }],
    });
  });

  const authResult = () => TestBed.inject(AuthGuard).canActivate(sellerRoute);

  it('sends visitors to the login page', () => {
    tokenStorage.getUser.and.returnValue(null);
    expect((authResult() as UrlTree).toString()).toBe('/login');
  });

  it('sends users without the required role to the products page', () => {
    tokenStorage.getUser.and.returnValue({ role: 'CLIENT' });
    expect((authResult() as UrlTree).toString()).toBe('/products');
  });

  it('lets users with the required role in', () => {
    tokenStorage.getUser.and.returnValue({ role: 'SELLER' });
    expect(authResult()).toBeTrue();
  });

  it('keeps logged-in users away from the login page', () => {
    tokenStorage.getToken.and.returnValue('token');
    expect((TestBed.inject(NoAuthGuard).canActivate() as UrlTree).toString()).toBe('/products');
    tokenStorage.getToken.and.returnValue(null);
    expect(TestBed.inject(NoAuthGuard).canActivate()).toBeTrue();
  });
});
