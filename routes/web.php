<?php

use App\Http\Controllers\SiteController;
use Illuminate\Support\Facades\Route;

Route::get('/', [SiteController::class, 'create']);
Route::post('/sites', [SiteController::class, 'store']);
Route::get('/sites/{site}', [SiteController::class, 'show']);
Route::put('/sites/{site}', [SiteController::class, 'update']);
Route::post('/sites/{site}/notes', [SiteController::class, 'addNote']);
Route::post('/sites/{site}/build', [SiteController::class, 'build']);
Route::post('/sites/{site}/resolve', [SiteController::class, 'resolve']);
Route::post('/sites/{site}/regenerate/{section}', [SiteController::class, 'regenerate']);
Route::post('/sites/{site}/publish', [SiteController::class, 'publish']);
Route::get('/s/{slug}', [SiteController::class, 'publicSite']);