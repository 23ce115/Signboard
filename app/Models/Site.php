<?php
namespace App\Models;
use Illuminate\Database\Eloquent\Model;

class Site extends Model
{
    protected $guarded = [];
    protected $casts = ['inputs' => 'array', 'content' => 'array', 'published_at' => 'datetime'];

    public function sources() { return $this->hasMany(Source::class); }
    public function conflicts() { return $this->hasMany(Conflict::class); }
}