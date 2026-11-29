<?php

use App\Http\Controllers\SiteController;
use Illuminate\Support\Facades\Route;

Route::get('/', [SiteController::class, 'create']);
Route::post('/sites', [SiteController::class, 'store']);
Route::get('/sites/{site}', [SiteController::class, 'show']);
Route::put('/sites/{site}', [SiteController::class, 'update']);
Route::post('/sites/{site}/notes', [SiteController::class, 'addNote']);
Route::post('/sites/{site}/files', [SiteController::class, 'addFiles']);
Route::post('/sites/{site}/photos', [SiteController::class, 'savePhotos']);
Route::post('/sites/{site}/build', [SiteController::class, 'build']);
Route::post('/sites/{site}/resolve', [SiteController::class, 'resolve']);
Route::post('/sites/{site}/regenerate/{section}', [SiteController::class, 'regenerate']);
Route::get('/sites/{site}/preview', [SiteController::class, 'preview']);
Route::post('/sites/{site}/inline', [SiteController::class, 'inline']);
Route::post('/sites/{site}/publish-now', [SiteController::class, 'publishNow']);
Route::post('/sites/{site}/redesign-json', [SiteController::class, 'redesignJson']);
Route::post('/sites/{site}/regenerate-json/{section}', [SiteController::class, 'regenerateJson']);
Route::post('/sites/{site}/redesign', [SiteController::class, 'redesign']);
Route::post('/sites/{site}/publish', [SiteController::class, 'publish']);
Route::get('/s/{slug}', [SiteController::class, 'publicSite']);
