import { Component, OnInit } from '@angular/core';
import { Category, CategoryService } from 'src/app/services/category.service';
import Swal from 'sweetalert2';

@Component({
  selector: 'app-view-categories',
  templateUrl: './view-categories.component.html',
  styleUrls: ['./view-categories.component.css']
})
export class ViewCategoriesComponent implements OnInit{
  categories: Category[] = [];
  editingCategoryId: number | null = null;
  editCategory: Category | null = null;
  savingCategory = false;
  loading = true;
  loadError = false;

  constructor(private _category:CategoryService){}
  ngOnInit(): void {
    this._category.categories().subscribe({
      next: (categories: Category[]) => {
        this.categories = categories;
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.loadError = true;
        Swal.fire('Error', 'Unable to load categories.', 'error');
      }
    });
  }

  beginEdit(category: Category): void {
    this.editingCategoryId = category.cid;
    this.editCategory = { ...category, description: category.description || '' };
  }

  cancelEdit(): void {
    this.editingCategoryId = null;
    this.editCategory = null;
    this.savingCategory = false;
  }

  saveCategory(): void {
    if (!this.editCategory || this.savingCategory) {
      return;
    }

    const category: Category = {
      ...this.editCategory,
      title: this.editCategory.title.trim(),
      description: this.editCategory.description.trim()
    };
    if (!category.title) {
      Swal.fire('Missing title', 'Enter a category title before saving.', 'warning');
      return;
    }

    this.savingCategory = true;
    this._category.updateCategory(category).subscribe({
      next: (updatedCategory) => {
        this.categories = this.categories.map((item) =>
          item.cid === category.cid ? updatedCategory : item
        );
        this.cancelEdit();
        Swal.fire('Updated', 'Category details have been saved.', 'success');
      },
      error: (error) => {
        this.savingCategory = false;
        const message = typeof error.error === 'string'
          ? error.error
          : 'Unable to update the category.';
        Swal.fire('Update failed', message, 'error');
      }
    });
  }

  public deleteCategory(cid: number): void {
    Swal.fire({
      icon:'info',
      showCancelButton:true,
      confirmButtonText: 'Delete',
      title: 'Are you sure you want to delete this category?',
    }).then((result)=>{
      if (result.isConfirmed) {
        this._category.deleteCategory(cid).subscribe({
          next: () => {
            this.categories = this.categories.filter((category) => category.cid !== cid);
            if (this.editingCategoryId === cid) {
              this.cancelEdit();
            }
            Swal.fire('Deleted', 'Category deleted successfully.', 'success');
          },
          error: () => Swal.fire('Delete failed', 'Unable to delete the category.', 'error')
        });
      }
    });
  }
}
