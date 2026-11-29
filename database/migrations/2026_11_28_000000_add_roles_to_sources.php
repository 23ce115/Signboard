<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('sources', function (Blueprint $t) {
            $t->string('role', 20)->nullable()->after('type');      // menu | gallery | team
            $t->string('path', 500)->nullable()->after('label');    // where the uploaded file is stored
            $t->string('caption', 150)->nullable()->after('path');  // photo caption, or team member name/role
        });
    }

    public function down(): void
    {
        Schema::table('sources', function (Blueprint $t) {
            $t->dropColumn(['role', 'path', 'caption']);
        });
    }
};
