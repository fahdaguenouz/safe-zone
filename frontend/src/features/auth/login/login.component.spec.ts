import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  const authService = jasmine.createSpyObj('AuthService', ['login', 'setLoggedInUser']);
  const userService = jasmine.createSpyObj('UserService', ['getProfile']);
  const tokenStorage = jasmine.createSpyObj('TokenStorageService', ['saveToken', 'getUser']);
  const router = jasmine.createSpyObj('Router', ['navigate']);
  const toast = jasmine.createSpyObj('ToasterService', ['showSuccess', 'showError']);
  let component: LoginComponent;

  beforeEach(() => {
    authService.setLoggedInUser.calls.reset();
    component = new LoginComponent(
      new FormBuilder(), authService, userService, tokenStorage, router, toast,
    );
    component.ngOnInit();
    component.loginForm.setValue({ username: 'john', password: 'secret1' });
  });

  it('lets the user try again after a wrong password', () => {
    authService.login.and.returnValue(throwError(() => ({ error: { message: 'Wrong' } })));
    component.onSubmit();
    expect(component.isLoading).toBeFalse();
    expect(component.errorMessage).toBe('Wrong');
  });

  it('loads the full profile, including the avatar', () => {
    const profile = { username: 'john', avatarMediaId: 'https://img/avatar.png' };
    authService.login.and.returnValue(of({ token: 't' }));
    userService.getProfile.and.returnValue(of(profile));
    component.onSubmit();
    expect(authService.setLoggedInUser).toHaveBeenCalledWith(profile);
  });

  it('still logs in when the profile cannot be loaded', () => {
    const tokenUser = { username: 'john' };
    authService.login.and.returnValue(of({ token: 't' }));
    userService.getProfile.and.returnValue(throwError(() => new Error('down')));
    tokenStorage.getUser.and.returnValue(tokenUser);
    component.onSubmit();
    expect(authService.setLoggedInUser).toHaveBeenCalledWith(tokenUser);
  });
});
