import { Component, Inject, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { User } from '../../../models/user.model';
import { ToasterService } from '../../../shared/components/Toaster/toast';
import { imageFileError, MediaService } from '../../../services/media.service';

@Component({
  selector: 'app-profile-update-dialog',
  templateUrl: './profile-update.component.html',
  styleUrls: ['./profile-update.component.scss'],
  standalone: false,
})
export class ProfileUpdateDialogComponent implements OnInit {
  updateForm: FormGroup;
  avatarPreview: string | ArrayBuffer | null = null;
  selectedFile: File | null = null;
  isUploading = false;

  constructor(
    private fb: FormBuilder,
    private dialogRef: MatDialogRef<ProfileUpdateDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data: User,
    private toast: ToasterService,
    private mediaService: MediaService,
  ) {
    this.updateForm = this.fb.group({
      firstName: [
        data.firstName || '',
        [Validators.required, Validators.pattern(/\S/), Validators.maxLength(50)],
      ],
      lastName: [
        data.lastName || '',
        [Validators.required, Validators.pattern(/\S/), Validators.maxLength(50)],
      ],
    });
    if (data.avatarMediaId) {
      mediaService.buildMediaUrl(data.avatarMediaId).subscribe((mediaUrl) => {
        this.avatarPreview = mediaUrl || '/images/default-avatar.svg';
      });
    }
  }

  ngOnInit(): void {}

  onFileSelected(event: any): void {
    const file = event.target.files[0];
    if (!file) return;

    const error = imageFileError(file);
    if (error) {
      this.toast.showError(error);
      return;
    }

    this.selectedFile = file;
    const reader = new FileReader();
    reader.onload = () => (this.avatarPreview = reader.result);
    reader.readAsDataURL(file);
  }

  onSave() {
    if (this.updateForm.invalid) return;

    this.isUploading = true;
    this.dialogRef.close({
      ...this.updateForm.value,
      file: this.selectedFile,
    });
  }
}
