<?php

namespace App\Providers;

use Illuminate\Support\Facades\URL;
use Illuminate\Support\ServiceProvider;

class AppServiceProvider extends ServiceProvider
{
    public function register(): void
    {
        //
    }

    public function boot(): void
    {
        // Behind a tunnel such as ngrok the request arrives as https, but php artisan serve
        // only sees http. Use https for links only when the tunnel says so, so the same
        // setup also works at http://127.0.0.1:8000.
        if (request()->header('x-forwarded-proto') === 'https') {
            URL::forceScheme('https');
        }
    }
}
