<?php
namespace App\Models;
use Illuminate\Database\Eloquent\Model;

class Conflict extends Model
{
    protected $guarded = [];
    protected $casts = ['options' => 'array'];
}
