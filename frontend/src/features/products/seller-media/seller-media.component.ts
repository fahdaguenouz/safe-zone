import { Component, OnInit } from '@angular/core';
import { switchMap } from 'rxjs';
import { Product } from '../../../models/product.model';
import { imageFileError, MediaService } from '../../../services/media.service';
import { ProductService } from '../../../services/product.service';
import { ToasterService } from '../../../shared/components/Toaster/toast';

/** One page to add and remove the images of all the seller's products. */
@Component({
  selector: 'app-seller-media',
  templateUrl: './seller-media.component.html',
  styleUrls: ['./seller-media.component.scss'],
  standalone: false,
})
export class SellerMediaComponent implements OnInit {
  readonly maxImages = 4;
  products: Product[] = [];
  isLoading = true;
  /** The product being saved. Only one change at a time, so none is overwritten. */
  busyId: string | null = null;

  constructor(
    private productService: ProductService,
    protected mediaService: MediaService,
    private toast: ToasterService,
  ) {}

  ngOnInit(): void {
    this.productService.getMyProducts().subscribe({
      next: (products) => {
        this.products = products;
        this.isLoading = false;
      },
      error: () => {
        this.isLoading = false;
        this.toast.showError('Failed to load your images');
      },
    });
  }

  addImage(product: Product, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = ''; // Lets the user pick the same file again
    if (!file) return;

    const error = imageFileError(file);
    if (error) {
      this.toast.showError(error);
      return;
    }

    this.busyId = product.id!;
    this.mediaService
      .uploadImage(file)
      .pipe(switchMap(([mediaId]) => this.save(product, [...(product.mediaIds ?? []), mediaId])))
      .subscribe(this.result('Image added'));
  }

  removeImage(product: Product, mediaId: string): void {
    this.busyId = product.id!;
    this.save(
      product,
      product.mediaIds!.filter((id) => id !== mediaId),
    ).subscribe(this.result('Image removed'));
  }

  private save(product: Product, mediaIds: string[]) {
    return this.productService
      .updateProduct(product.id!, { ...product, mediaIds })
      .pipe(switchMap(() => this.productService.getMyProducts()));
  }

  private result(message: string) {
    return {
      next: (products: Product[]) => {
        this.products = products;
        this.busyId = null;
        this.toast.showSuccess(message);
      },
      error: (err: any) => {
        this.busyId = null;
        this.toast.showError(err.error?.message || 'Could not save the change');
      },
    };
  }
}
