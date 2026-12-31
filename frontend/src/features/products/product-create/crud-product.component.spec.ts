import { FormBuilder } from '@angular/forms';
import { of, throwError } from 'rxjs';
import { AddProductComponent } from './crud-product.component';

describe('AddProductComponent images', () => {
  const png = (name: string) => new File(['x'], name, { type: 'image/png' });
  let productService: any;
  let component: AddProductComponent;
  let mediaService: any;

  beforeEach(() => {
    productService = {
      getCategories: () => of([]),
      getProductById: () => of({
        name: 'Phone', description: 'Nice', price: 10, stockQuantity: 1, category: 'Electronics',
        mediaIds: ['A', 'B', 'C'],
      }),
      updateProduct: jasmine.createSpy().and.returnValue(of(null)),
    };
    const toast = jasmine.createSpyObj('ToasterService', [
      'showInfo', 'showError', 'showSuccess', 'showWarning',
    ]);
    mediaService = {
      uploadImage: (file: File) => of([file.name]),
      buildMediaUrl: (id: string) => of(`blob:${id}`),
    };
    const router: any = { navigate: () => {} };
    const route: any = { snapshot: { paramMap: { get: () => '1' } } };
    component = new AddProductComponent(
      new FormBuilder(), productService, toast, mediaService, router, route, {} as any,
    );
    component.ngOnInit();
  });

  const savedIds = () =>
    productService.updateProduct.calls.mostRecent().args[1].mediaIds;

  it('removes only the middle image', () => {
    component.removeMedia(1);
    component.onSubmit();
    expect(savedIds()).toEqual(['A', 'C']);
  });

  it('removes the right image among saved and new ones', () => {
    component.removeMedia(0);
    component.handleFiles([png('D'), png('E')]); // B, C, D, E
    component.removeMedia(2);
    component.onSubmit();
    expect(savedIds()).toEqual(['B', 'C', 'E']);
  });

  it('adds a new image after the saved ones', () => {
    component.removeMedia(1);
    component.handleFiles([png('D')]);
    component.onSubmit();
    expect(savedIds()).toEqual(['A', 'C', 'D']);
  });

  it('replaces the second image and keeps its position', () => {
    component.replaceMedia(1, { target: { files: [png('D')], value: 'D' } } as any);
    component.onSubmit();
    expect(savedIds()).toEqual(['A', 'D', 'C']);
  });

  it('retries only the image that failed to upload', () => {
    const uploaded: string[] = [];
    let online = false;
    mediaService.uploadImage = (file: File) => {
      uploaded.push(file.name);
      return file.name === 'E' && !online ? throwError(() => new Error('down')) : of([file.name]);
    };
    component.removeMedia(0);
    component.handleFiles([png('D')]);
    component.removeMedia(0);
    component.handleFiles([png('E')]); // C, D, E

    component.onSubmit();
    expect(productService.updateProduct).not.toHaveBeenCalled();

    online = true;
    component.onSubmit();
    expect(uploaded).toEqual(['D', 'E', 'E']);
    expect(savedIds()).toEqual(['C', 'D', 'E']);
  });
});
