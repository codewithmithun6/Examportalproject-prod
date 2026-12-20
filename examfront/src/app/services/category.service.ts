import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import baseUrl from './helper';

export interface Category {
  cid: number;
  title: string;
  description: string;
}

@Injectable({
  providedIn: 'root'
})
export class CategoryService {

  constructor(private _http:HttpClient) { }

  // load all the categories
  public categories(){
    return this._http.get<Category[]>(`${baseUrl}/category/`);

  }

  // add category
  public addCategory(category:any){
    return this._http.post(`${baseUrl}/category/`,category)

  }

  public updateCategory(category: Category){
    return this._http.put<Category>(`${baseUrl}/category/${category.cid}`, category);
  }

  // delete categry by id
  public deleteCategory(cid:any){
    return this._http.delete(`${baseUrl}/category/${cid}`);

  }
}
