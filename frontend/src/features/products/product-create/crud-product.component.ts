import { Component, OnInit, TemplateRef, ViewChild } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { ProductService } from '../../../services/product.service';
import { ToasterService } from '../../../shared/components/Toaster/toast';
import { catchError, forkJoin, map, of } from 'rxjs';
import { imageFileError, MediaService } from '../../../services/media.service';
import { ActivatedRoute, Router } from '@angular/router';
import { MatDialog } from '@angular/material/dialog';
import { Product } from '../../../models/product.model';

/** One image in the form: already saved (media) or newly picked (file). */
interface ImageItem {
  previewUrl: string;
  mediaId?: string;
  file?: File;
}

@Component({
  standalone: false,
  selector: 'app-crud-product',
  templateUrl: './crud-product.component.html',
  styleUrls: ['./crud-product.component.scss'],
})
export class AddProductComponent implements OnInit {
  @ViewChild('imagePreviewDialog') imagePreviewDialog!: TemplateRef<any>;

  productForm!: FormGroup;
  maxMedia = 4;
  isEditMode = false;
  productId: string | null = null;
  formSubmitted = false;
  isSubmitting = false;
  isDragOver = false;
  uploadProgress = 0;
  isSubmitMode = false;
  images: ImageItem[] = [];
  categories: any[] = [];
  selectedPreviewImage: string | null = null;

  constructor(
    private fb: FormBuilder,
    private productService: ProductService,
    private toast: ToasterService,
    protected mediaService: MediaService,
    private router: Router,
    private route: ActivatedRoute,
    private dialog: MatDialog,
  ) {}

  ngOnInit(): void {
    this.initForm();
    this.loadCategories();
    this.checkEditMode();
  }

  initForm(): void {
    this.productForm = this.fb.group({
      name: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
      description: ['', [Validators.required, Validators.maxLength(500)]],
      price: [null, [Validators.required, Validators.min(0.01)]],
      stockQuantity: [1, [Validators.required, Validators.min(0)]],
      category: ['', [Validators.required]],
    });
  }

  loadCategories(): void {
    this.productService.getCategories().subscribe({
      next: (data) => (this.categories = data),
      error: () => this.toast.showError('Failed to load categories'),
    });
  }

  checkEditMode(): void {
    this.productId = this.route.snapshot.paramMap.get('id');
    if (this.productId) {
      this.isEditMode = true;
      this.productService.getProductById(this.productId).subscribe({
        next: (product) => {
          this.productForm.patchValue(product);
          this.images = (product.mediaIds || []).map((mediaId) => {
            const imageItem = { previewUrl: mediaId, mediaId };
            this.mediaService.buildMediaUrl(mediaId).subscribe((url) => {
              imageItem.previewUrl = url;
            });
            return imageItem;
          });
        },
        error: () => {
          this.toast.showError('Failed to load product');
          void this.router.navigate(['/seller-dashboard']);
        },
      });
    }
  }

  // Drag & Drop Handlers
  onDragOver(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = true;
  }

  onDragLeave(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = false;
  }

  onDrop(event: DragEvent): void {
    event.preventDefault();
    event.stopPropagation();
    this.isDragOver = false;

    const droppedFiles = event.dataTransfer?.files;
    if (droppedFiles) {
      this.handleFiles(Array.from(droppedFiles));
    }
  }

  onFileSelected(event: any): void {
    const selectedFiles = event.target.files;
    if (selectedFiles) {
      this.handleFiles(Array.from(selectedFiles));
    }
  }

  /** Puts the new file in the same position as the old image. */
  replaceMedia(index: number, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;

    const error = imageFileError(file);
    if (error) {
      this.toast.showError(error);
      return;
    }
    this.images[index] = this.createImage(file);
  }

  private createImage(file: File): ImageItem {
    const image: ImageItem = { previewUrl: '', file };
    const reader = new FileReader();
    reader.onload = () => {
      image.previewUrl = reader.result as string;
    };
    reader.readAsDataURL(file);
    return image;
  }

  handleFiles(newFiles: File[]): void {
    const validFiles = newFiles.filter((file) => {
      const error = imageFileError(file);
      if (error) {
        this.toast.showError(error);
        return false;
      }
      return true;
    });

    const remainingSlots = this.maxMedia - this.images.length;
    const filesToAdd = validFiles.slice(0, remainingSlots);

    if (validFiles.length > remainingSlots) {
      this.toast.showWarning(
        `Only ${remainingSlots} more image${remainingSlots !== 1 ? 's' : ''} can be added`,
      );
    }

    // Added right away so the order never depends on which preview loads first
    filesToAdd.forEach((file) => this.images.push(this.createImage(file)));
  }

  removeMedia(index: number): void {
    this.images.splice(index, 1);
    this.toast.showInfo('Image removed');
  }

  viewImage(url: string): void {
    this.selectedPreviewImage = url;
    this.dialog.open(this.imagePreviewDialog, {
      maxWidth: '90vw',
      maxHeight: '90vh',
    });
  }

  closePreview(): void {
    this.dialog.closeAll();
    this.selectedPreviewImage = null;
  }

  onSubmit(): void {
    this.isSubmitMode = false;
    this.formSubmitted = true;

    if (this.productForm.invalid) {
      this.toast.showError('Please fill in all required fields correctly');
      return;
    }

    if (this.images.length === 0) {
      this.toast.showError('At least one product image is required');
      return;
    }

    this.isSubmitting = true;

    // Snapshot, so edits made while uploading cannot mix up the images
    const images = [...this.images];
    const newImages = images.filter((image) => !image.mediaId);

    if (newImages.length === 0) {
      this.saveProduct(images.map((image) => image.mediaId!));
      return;
    }

    // Upload new files first, then save every image in the order shown on screen
    this.uploadProgress = 0;
    const uploads = newImages.map((image) =>
      this.mediaService.uploadImage(image.file!).pipe(
        // Remember it right away: a retry then only sends the images that failed
        map(([mediaId]) => (image.mediaId = mediaId)),
        catchError((err) => {
          console.error(err);
          return of(null);
        }),
      ),
    );
    forkJoin(uploads).subscribe(() => {
      const failed = newImages.filter((image) => !image.mediaId);
      if (failed.length > 0) {
        this.isSubmitting = false;
        const names = failed.map((image) => image.file!.name).join(', ');
        this.toast.showError(`Could not upload ${names}. Please try again.`);
        return;
      }
      this.saveProduct(images.map((image) => image.mediaId!));
    });
  }

  saveProduct(mediaIds: string[]): void {
    const payload = {
      ...this.productForm.value,
      mediaIds,
    };

    const action$ = this.isEditMode
      ? this.productService.updateProduct(this.productId!, payload)
      : this.productService.createProduct(payload);

    action$.subscribe({
      next: () => {
        this.toast.showSuccess(`Product ${this.isEditMode ? 'updated' : 'created'} successfully!`);
        void this.router.navigate(['/seller-dashboard']);
      },
      error: (err) => {
        console.error(err);
        this.isSubmitting = false;
        this.toast.showError(err.error?.message || 'Operation failed. Please try again.');
      },
    });
  }
}
