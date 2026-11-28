<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('sites', function (Blueprint $t) {
            $t->id();
            $t->string('slug')->unique();
            $t->string('business_name');
            $t->string('city')->nullable();
            $t->json('inputs')->nullable();
            $t->json('content')->nullable();
            $t->enum('status', ['draft', 'published'])->default('draft');
            $t->timestamp('published_at')->nullable();
            $t->timestamps();
        });

        Schema::create('sources', function (Blueprint $t) {
            $t->id();
            $t->foreignId('site_id')->constrained()->cascadeOnDelete();
            $t->string('type');
            $t->string('label', 500);
            $t->longText('text')->nullable();
            $t->string('status')->default('ok');
            $t->timestamps();
        });

        Schema::create('conflicts', function (Blueprint $t) {
            $t->id();
            $t->foreignId('site_id')->constrained()->cascadeOnDelete();
            $t->string('field');
            $t->json('options');
            $t->string('resolved_value')->nullable();
            $t->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('conflicts');
        Schema::dropIfExists('sources');
        Schema::dropIfExists('sites');
    }
};