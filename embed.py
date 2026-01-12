from transformers import CLIPProcessor, CLIPModel
from PIL import Image
import torch

# Set up device: use MPS if available on Mac Silicon
device = torch.device("mps" if torch.backends.mps.is_available() else "cpu")

# Load the CLIP model and processor, and move the model to the device
model = CLIPModel.from_pretrained("openai/clip-vit-base-patch32").to(device)
processor = CLIPProcessor.from_pretrained("openai/clip-vit-base-patch32")

# Open images and ensure they are in RGB mode
image1 = Image.open("pic0.0_195.0.png").convert("RGB")
image2 = Image.open("pic0_620.png").convert("RGB")

with torch.no_grad():
    # Process images to obtain input tensors
    inputs1 = processor(images=image1, return_tensors="pt")
    inputs2 = processor(images=image2, return_tensors="pt")
    
    # Move all tensors in the processor output to the target device
    inputs1 = {k: v.to(device) for k, v in inputs1.items()}
    inputs2 = {k: v.to(device) for k, v in inputs2.items()}
    
    # Extract image features using CLIP's image encoder
    embedding1 = model.get_image_features(**inputs1)
    embedding2 = model.get_image_features(**inputs2)
    
    # Normalize embeddings and compute cosine similarity
    embedding1 = embedding1 / embedding1.norm(dim=-1, keepdim=True)
    embedding2 = embedding2 / embedding2.norm(dim=-1, keepdim=True)
    similarity = torch.sum(embedding1 * embedding2, dim=-1)

print("Cosine similarity:", similarity.item())
