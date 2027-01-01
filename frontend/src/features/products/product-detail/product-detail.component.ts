import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { ProductService } from '../../../services/product.service';
import { Product } from '../../../models/product.model';
import { PublicUser } from '../../../models/user.model';
import { MediaService } from '../../../services/media.service';

@Component({
  selector: 'app-product-detail',
  templateUrl: './product-detail.component.html',
  styleUrls: ['./product-detail.component.scss'],
  standalone: false,
})
export class ProductDetailComponent implements OnInit {
  product: Product | null = null;
  selectedImageIndex = 0;
  isLoading = true;
  seller: PublicUser | null = null;
  constructor(
    private route: ActivatedRoute,
    private productService: ProductService,
    protected mediaService: MediaService,
  ) {}

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.productService.getProductById(id).subscribe({
        next: (data) => {
          this.product = data;
          this.isLoading = false;
          this.fetchSellerInfo(data.sellerId);
        },
        error: () => (this.isLoading = false),
      });
    }
  }

  fetchSellerInfo(sellerId: string) {
    this.productService.getSeller(sellerId).subscribe({
      next: (user) => (this.seller = user),
      error: (err) => {
        if (err.status !== 401) {
          console.error('Could not fetch seller info');
        }
      },
    });
  }

  changeImage(index: number) {
    this.selectedImageIndex = index;
  }

  nextImage() {
    if (!this.product?.mediaIds?.length) {
      return;
    }

    this.selectedImageIndex = (this.selectedImageIndex + 1) % this.product.mediaIds.length;
  }
  prevImage() {
    if (!this.product?.mediaIds?.length) {
      return;
    }

    this.selectedImageIndex =
      (this.selectedImageIndex - 1 + this.product.mediaIds.length) % this.product.mediaIds.length;
  }

  onImageError(event: Event): void {
    const img = event.target as HTMLImageElement;
    img.src = '/images/product.jpeg';
  }
}
